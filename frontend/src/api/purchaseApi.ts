import type { ApiResponse } from "../types/api";
import type {
  Purchase,
  PurchaseCreatePayload,
  PurchaseStatus,
  PurchaseUpdatePayload,
} from "../types/purchase";
import apiClient from "./client";

export async function listPurchasesApi(businessId: string): Promise<Purchase[]> {
  const response = await apiClient.get<ApiResponse<Purchase[]>>("/purchases", {
    params: { businessId },
  });
  return response.data.data;
}

export async function getPurchaseApi(id: string, businessId: string): Promise<Purchase> {
  const response = await apiClient.get<ApiResponse<Purchase>>(`/purchases/${id}`, {
    params: { businessId },
  });
  return response.data.data;
}

export async function createPurchaseApi(payload: PurchaseCreatePayload): Promise<Purchase> {
  const response = await apiClient.post<ApiResponse<Purchase>>("/purchases", payload);
  return response.data.data;
}

export async function updatePurchaseApi(
  id: string,
  businessId: string,
  payload: PurchaseUpdatePayload,
): Promise<Purchase> {
  const response = await apiClient.put<ApiResponse<Purchase>>(`/purchases/${id}`, payload, {
    params: { businessId },
  });
  return response.data.data;
}

export async function updatePurchaseStatusApi(
  id: string,
  businessId: string,
  status: PurchaseStatus,
): Promise<Purchase> {
  const response = await apiClient.patch<ApiResponse<Purchase>>(
    `/purchases/${id}/status`,
    null,
    { params: { businessId, status } },
  );
  return response.data.data;
}

export async function markPurchaseDeliveredApi(
  id: string,
  businessId: string,
  actualDeliveryDate?: string,
): Promise<Purchase> {
  const response = await apiClient.patch<ApiResponse<Purchase>>(
    `/purchases/${id}/deliver`,
    null,
    {
      params: actualDeliveryDate ? { businessId, actualDeliveryDate } : { businessId },
    },
  );
  return response.data.data;
}
