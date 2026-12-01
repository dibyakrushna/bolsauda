import type { ApiResponse } from "../types/api";
import type {
  Product,
  ProductCreatePayload,
  ProductFormPayload,
} from "../types/product";
import apiClient from "./client";

export async function listProductsApi(businessId: string): Promise<Product[]> {
  const response = await apiClient.get<ApiResponse<Product[]>>("/products", {
    params: { businessId },
  });
  return response.data.data;
}

export async function getProductApi(id: string, businessId: string): Promise<Product> {
  const response = await apiClient.get<ApiResponse<Product>>(`/products/${id}`, {
    params: { businessId },
  });
  return response.data.data;
}

export async function createProductApi(payload: ProductCreatePayload): Promise<Product> {
  const response = await apiClient.post<ApiResponse<Product>>("/products", payload);
  return response.data.data;
}

export async function updateProductApi(
  id: string,
  businessId: string,
  payload: ProductFormPayload,
): Promise<Product> {
  const response = await apiClient.put<ApiResponse<Product>>(`/products/${id}`, payload, {
    params: { businessId },
  });
  return response.data.data;
}

export async function deactivateProductApi(id: string, businessId: string): Promise<Product> {
  const response = await apiClient.patch<ApiResponse<Product>>(
    `/products/${id}/deactivate`,
    null,
    { params: { businessId } },
  );
  return response.data.data;
}

export async function searchProductsApi(
  businessId: string,
  keyword: string,
): Promise<Product[]> {
  const response = await apiClient.get<ApiResponse<Product[]>>("/products/search", {
    params: { businessId, keyword },
  });
  return response.data.data;
}
