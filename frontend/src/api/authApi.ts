import axios from "axios";
import type { ApiResponse, ErrorResponse } from "../types/api";
import type { AuthResponse, LoginRequest, RegisterRequest } from "../types/auth";
import apiClient from "./client";

export interface ParsedApiError {
  message: string;
  fieldErrors?: Record<string, string>;
}

export async function loginApi(payload: LoginRequest): Promise<AuthResponse> {
  const response = await apiClient.post<ApiResponse<AuthResponse>>("/auth/login", payload);
  return response.data.data;
}

export async function registerApi(payload: RegisterRequest): Promise<AuthResponse> {
  const response = await apiClient.post<ApiResponse<AuthResponse>>("/auth/register", payload);
  return response.data.data;
}

export function parseApiError(error: unknown, fallbackMessage: string): ParsedApiError {
  if (axios.isAxiosError(error)) {
    const data = error.response?.data as Partial<ErrorResponse> | undefined;
    if (data?.message) {
      return {
        message: data.message,
        fieldErrors: data.errors,
      };
    }
    if (error.response) {
      return { message: `Request failed with HTTP ${error.response.status}` };
    }
    return { message: error.message || fallbackMessage };
  }
  if (error instanceof Error) {
    return { message: error.message };
  }
  return { message: fallbackMessage };
}
