import type { ProductUnit } from "./product";

export interface SupplierQuotationComparison {
  quotationId: string;
  supplierId: string;
  supplierName: string;
  quotedQuantity: number | string;
  unit: ProductUnit;
  unitPrice: number | string;
  subtotal: number | string;
  transportCharge: number | string | null;
  otherCharges: number | string | null;
  totalAmount: number | string | null;
  totalAmountComplete: boolean;
  quotationDate: string;
  expectedDeliveryDate: string | null;
}

export interface QuotationComparisonResponse {
  productId: string;
  productName: string;
  requestedQuantity: number | string | null;
  unit: ProductUnit;
  comparisons: SupplierQuotationComparison[];
}
