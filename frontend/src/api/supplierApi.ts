import type { ApiResponse } from "../types/api";
import type {
  Supplier,
  SupplierCreatePayload,
  SupplierFormPayload,
} from "../types/supplier";
import apiClient from "./client";

export async function listSuppliersApi(businessId: string): Promise<Supplier[]> {
  const response = await apiClient.get<ApiResponse<Supplier[]>>("/suppliers", {
    params: { businessId },
  });
  return response.data.data;
}

export async function getSupplierApi(id: string, businessId: string): Promise<Supplier> {
  const response = await apiClient.get<ApiResponse<Supplier>>(`/suppliers/${id}`, {
    params: { businessId },
  });
  return response.data.data;
}

export async function createSupplierApi(payload: SupplierCreatePayload): Promise<Supplier> {
  const response = await apiClient.post<ApiResponse<Supplier>>("/suppliers", payload);
  return response.data.data;
}

export async function updateSupplierApi(
  id: string,
  businessId: string,
  payload: SupplierFormPayload,
): Promise<Supplier> {
  const response = await apiClient.put<ApiResponse<Supplier>>(`/suppliers/${id}`, payload, {
    params: { businessId },
  });
  return response.data.data;
}

export async function deactivateSupplierApi(id: string, businessId: string): Promise<Supplier> {
  const response = await apiClient.patch<ApiResponse<Supplier>>(
    `/suppliers/${id}/deactivate`,
    null,
    { params: { businessId } },
  );
  return response.data.data;
}

export async function searchSuppliersApi(
  businessId: string,
  keyword: string,
): Promise<Supplier[]> {
  const response = await apiClient.get<ApiResponse<Supplier[]>>("/suppliers/search", {
    params: { businessId, keyword },
  });
  return response.data.data;
}
