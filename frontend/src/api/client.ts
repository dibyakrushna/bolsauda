import axios from "axios";
import type { ErrorResponse } from "../types/api";
import { clearAccessToken, getAccessToken } from "../utils/authStorage";
import { API_CONFIG } from "./config";

export const AUTH_UNAUTHORIZED_EVENT = "bolsauda:unauthorized";
export const AUTH_FORBIDDEN_EVENT = "bolsauda:forbidden";

const apiClient = axios.create({
  baseURL: API_CONFIG.baseURL,
  timeout: API_CONFIG.timeoutMs,
  headers: {
    "Content-Type": "application/json",
    Accept: "application/json",
  },
});

apiClient.interceptors.request.use((config) => {
  const token = getAccessToken();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  if (typeof FormData !== "undefined" && config.data instanceof FormData) {
    if (typeof config.headers.set === "function") {
      config.headers.set("Content-Type", "multipart/form-data");
    } else {
      config.headers["Content-Type"] = "multipart/form-data";
    }
  }
  return config;
});

apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    if (axios.isAxiosError(error)) {
      const status = error.response?.status;
      const payload = error.response?.data as Partial<ErrorResponse> | undefined;

      if (status === 401) {
        clearAccessToken();
        window.dispatchEvent(
          new CustomEvent(AUTH_UNAUTHORIZED_EVENT, {
            detail: { message: payload?.message ?? "Session expired. Please sign in again." },
          }),
        );
      } else if (status === 403) {
        window.dispatchEvent(
          new CustomEvent(AUTH_FORBIDDEN_EVENT, {
            detail: { message: payload?.message ?? "You do not have permission to perform this action." },
          }),
        );
      }
    }
    return Promise.reject(error);
  },
);

export default apiClient;
