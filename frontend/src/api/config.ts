export function resolveApiBaseUrl(rawValue = import.meta.env.VITE_API_BASE_URL): string {
  if (typeof rawValue !== "string") {
    return "/api";
  }
  const trimmed = rawValue.trim().replace(/\/+$/, "");
  return trimmed || "/api";
}

export function resolveApiTimeoutMs(rawValue = import.meta.env.VITE_API_TIMEOUT_MS): number {
  const parsed = typeof rawValue === "string" ? Number(rawValue) : Number.NaN;
  return Number.isFinite(parsed) && parsed > 0 ? parsed : 30_000;
}

export const API_CONFIG = {
  baseURL: resolveApiBaseUrl(),
  timeoutMs: resolveApiTimeoutMs(),
} as const;
