import axios from "axios";
import type { ApiResponse, ComponentHealth, HealthResponse } from "../types/api";
import apiClient from "./client";

export type ServiceHealthStatus = "UP" | "DOWN" | "DEGRADED" | "UNKNOWN";

export interface ServiceHealthItem {
  status: ServiceHealthStatus;
  detail: string;
}

export interface SystemHealthSummary {
  overallStatus: "UP" | "DEGRADED" | "DOWN";
  checkedAt: string;
  frontend: ServiceHealthItem;
  backend: ServiceHealthItem;
  database: ServiceHealthItem;
  aiService: ServiceHealthItem;
}

function normalizeStatus(raw?: string | null): ServiceHealthStatus {
  const upper = raw?.trim().toUpperCase();
  if (upper === "UP") return "UP";
  if (upper === "DEGRADED") return "DEGRADED";
  if (upper === "DOWN") return "DOWN";
  return "UNKNOWN";
}

function isHealthResponse(value: unknown): value is HealthResponse {
  if (!value || typeof value !== "object") {
    return false;
  }
  const candidate = value as Partial<HealthResponse>;
  return (
    typeof candidate.status === "string" &&
    typeof candidate.dependencies === "object" &&
    candidate.dependencies !== null
  );
}

function unwrapHealthPayload(payload: unknown): HealthResponse | null {
  if (isHealthResponse(payload)) {
    return payload;
  }
  if (payload && typeof payload === "object" && "data" in payload) {
    const wrapped = (payload as Partial<ApiResponse<HealthResponse>>).data;
    if (isHealthResponse(wrapped)) {
      return wrapped;
    }
  }
  return null;
}

function toDependencyItem(
  component: ComponentHealth | undefined,
  missingDetail: string,
): ServiceHealthItem {
  if (!component) {
    return { status: "UNKNOWN", detail: missingDetail };
  }
  return {
    status: normalizeStatus(component.status),
    detail: component.detail?.trim() || missingDetail,
  };
}

/**
 * Checks the frontend container /health endpoint (or dev shell availability) without faking UP on failure.
 */
export async function checkFrontendHealth(
  fetchImpl: typeof fetch = globalThis.fetch,
): Promise<ServiceHealthItem> {
  if (typeof fetchImpl !== "function") {
    return { status: "UNKNOWN", detail: "Health probe unavailable in this environment" };
  }

  const controller = typeof AbortController !== "undefined" ? new AbortController() : null;
  const timeoutId = controller ? setTimeout(() => controller.abort(), 5000) : null;

  try {
    const response = await fetchImpl("/health", {
      method: "GET",
      headers: { Accept: "application/json" },
      cache: "no-store",
      signal: controller?.signal,
    });

    if (!response.ok) {
      return {
        status: "DOWN",
        detail: `Frontend health endpoint returned HTTP ${response.status}`,
      };
    }

    const contentType = response.headers.get("content-type")?.toLowerCase() ?? "";
    if (contentType.includes("application/json")) {
      const json = (await response.json()) as { status?: string };
      if (normalizeStatus(json?.status) === "UP") {
        return { status: "UP", detail: "Frontend Nginx /health endpoint OK" };
      }
      return {
        status: "DOWN",
        detail: `Unexpected frontend health status: ${json?.status ?? "unknown"}`,
      };
    }

    if (contentType.includes("text/html")) {
      return { status: "UP", detail: "Frontend UI active (dev server)" };
    }

    return { status: "DOWN", detail: "Unexpected response from frontend /health" };
  } catch {
    return { status: "DOWN", detail: "Frontend /health endpoint unreachable" };
  } finally {
    if (timeoutId !== null) {
      clearTimeout(timeoutId);
    }
  }
}

/**
 * Queries backend /api/health (unwrapped HealthStatusResponse) and derives separate
 * Frontend, Backend, Database, and AI Service statuses. Never marks an unreachable service UP.
 */
export async function fetchSystemHealth(options?: {
  fetchFrontend?: typeof fetch;
  getBackendHealth?: () => Promise<unknown>;
}): Promise<SystemHealthSummary> {
  const checkFrontend = () => checkFrontendHealth(options?.fetchFrontend ?? globalThis.fetch);
  const fetchBackend =
    options?.getBackendHealth ?? (async () => (await apiClient.get("/health")).data);

  const [frontend, backendResult] = await Promise.all([
    checkFrontend(),
    fetchBackend()
      .then((data) => ({ ok: true as const, data, error: null }))
      .catch((error: unknown) => ({ ok: false as const, data: null, error })),
  ]);

  let backend: ServiceHealthItem;
  let database: ServiceHealthItem;
  let aiService: ServiceHealthItem;

  if (backendResult.ok) {
    const parsed = unwrapHealthPayload(backendResult.data);
    if (!parsed) {
      backend = { status: "DOWN", detail: "Malformed response from /api/health" };
      database = { status: "UNKNOWN", detail: "Database status unavailable" };
      aiService = { status: "UNKNOWN", detail: "AI service status unavailable" };
    } else {
      backend = {
        status: normalizeStatus(parsed.status) === "DOWN" ? "DOWN" : "UP",
        detail:
          normalizeStatus(parsed.status) === "UP"
            ? "Spring Boot API reachable"
            : "Spring Boot API reachable (dependency degraded)",
      };
      database = toDependencyItem(
        parsed.dependencies?.database,
        "Database status not reported by backend",
      );
      aiService = toDependencyItem(
        parsed.dependencies?.aiService,
        "AI service status not reported by backend",
      );
    }
  } else {
    const err = backendResult.error;
    const axiosErr = axios.isAxiosError(err) ? err : null;
    const responsePayload = axiosErr?.response?.data;
    const degradedHealth = unwrapHealthPayload(responsePayload);

    if (degradedHealth) {
      // Backend /api/health intentionally returns HTTP 503 when PostgreSQL or ai-service is DOWN.
      backend = { status: "UP", detail: "Spring Boot API reachable (dependency issue)" };
      database = toDependencyItem(
        degradedHealth.dependencies?.database,
        "Database status not reported",
      );
      aiService = toDependencyItem(
        degradedHealth.dependencies?.aiService,
        "AI service status not reported",
      );
    } else if (axiosErr?.response) {
      backend = {
        status: "DOWN",
        detail: `Backend API returned HTTP ${axiosErr.response.status}`,
      };
      database = { status: "UNKNOWN", detail: "Cannot verify while backend is unavailable" };
      aiService = { status: "UNKNOWN", detail: "Cannot verify while backend is unavailable" };
    } else {
      backend = { status: "DOWN", detail: "Backend API unreachable" };
      database = { status: "UNKNOWN", detail: "Cannot verify while backend is unreachable" };
      aiService = { status: "UNKNOWN", detail: "Cannot verify while backend is unreachable" };
    }
  }

  let overallStatus: SystemHealthSummary["overallStatus"] = "UP";
  if (frontend.status === "DOWN" || backend.status === "DOWN") {
    overallStatus = "DOWN";
  } else if (database.status !== "UP" || aiService.status !== "UP") {
    overallStatus = "DEGRADED";
  }

  return {
    overallStatus,
    checkedAt: new Date().toISOString(),
    frontend,
    backend,
    database,
    aiService,
  };
}
