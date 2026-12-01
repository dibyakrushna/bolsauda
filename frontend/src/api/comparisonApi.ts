import type { ApiResponse } from "../types/api";
import type { QuotationComparisonResponse } from "../types/comparison";
import apiClient from "./client";

export async function compareProductApi(
  businessId: string,
  productId: string,
): Promise<QuotationComparisonResponse> {
  const response = await apiClient.get<ApiResponse<QuotationComparisonResponse>>(
    `/comparisons/products/${productId}`,
    { params: { businessId } },
  );
  return response.data.data;
}
