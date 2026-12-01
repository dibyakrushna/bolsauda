import type { ApiResponse } from "../types/api";
import type { Business, BusinessFormPayload } from "../types/business";
import apiClient from "./client";

export async function listBusinessesApi(): Promise<Business[]> {
  const response = await apiClient.get<ApiResponse<Business[]>>("/businesses");
  return response.data.data;
}

export async function getBusinessApi(id: string): Promise<Business> {
  const response = await apiClient.get<ApiResponse<Business>>(`/businesses/${id}`);
  return response.data.data;
}

export async function createBusinessApi(payload: BusinessFormPayload): Promise<Business> {
  const response = await apiClient.post<ApiResponse<Business>>("/businesses", payload);
  return response.data.data;
}

export async function updateBusinessApi(id: string, payload: BusinessFormPayload): Promise<Business> {
  const response = await apiClient.put<ApiResponse<Business>>(`/businesses/${id}`, payload);
  return response.data.data;
}

export async function deactivateBusinessApi(id: string): Promise<Business> {
  const response = await apiClient.patch<ApiResponse<Business>>(`/businesses/${id}/deactivate`);
  return response.data.data;
}
