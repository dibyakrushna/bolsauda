import type { ApiResponse } from "../types/api";
import type {
  Quotation,
  QuotationCreatePayload,
  QuotationUpdatePayload,
} from "../types/quotation";
import apiClient from "./client";

export async function listQuotationsApi(businessId: string): Promise<Quotation[]> {
  const response = await apiClient.get<ApiResponse<Quotation[]>>("/quotations", {
    params: { businessId },
  });
  return response.data.data;
}

export async function getQuotationApi(id: string, businessId: string): Promise<Quotation> {
  const response = await apiClient.get<ApiResponse<Quotation>>(`/quotations/${id}`, {
    params: { businessId },
  });
  return response.data.data;
}

export async function createQuotationApi(payload: QuotationCreatePayload): Promise<Quotation> {
  const response = await apiClient.post<ApiResponse<Quotation>>("/quotations", payload);
  return response.data.data;
}

export async function updateQuotationApi(
  id: string,
  businessId: string,
  payload: QuotationUpdatePayload,
): Promise<Quotation> {
  const response = await apiClient.put<ApiResponse<Quotation>>(`/quotations/${id}`, payload, {
    params: { businessId },
  });
  return response.data.data;
}

export async function confirmQuotationApi(id: string, businessId: string): Promise<Quotation> {
  const response = await apiClient.patch<ApiResponse<Quotation>>(
    `/quotations/${id}/confirm`,
    null,
    { params: { businessId } },
  );
  return response.data.data;
}

export async function rejectQuotationApi(id: string, businessId: string): Promise<Quotation> {
  const response = await apiClient.patch<ApiResponse<Quotation>>(
    `/quotations/${id}/reject`,
    null,
    { params: { businessId } },
  );
  return response.data.data;
}
