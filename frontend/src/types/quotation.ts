import type { ProductUnit } from "./product";

export type QuotationStatus = "DRAFT" | "CONFIRMED" | "REJECTED" | "EXPIRED";

export interface QuotationItem {
  id: string;
  productId: string;
  productName: string;
  quantity: number | string;
  unit: ProductUnit;
  unitPrice: number | string;
  lineTotal: number | string;
  notes: string | null;
}

export interface Quotation {
  id: string;
  businessId: string;
  businessName: string;
  supplierId: string;
  supplierName: string;
  quotationNumber: string | null;
  quotationDate: string;
  expectedDeliveryDate: string | null;
  transportCharge: number | string | null;
  otherCharges: number | string | null;
  discountAmount: number | string | null;
  subtotal: number | string;
  totalAmount: number | string | null;
  totalAmountComplete: boolean;
  notes: string | null;
  status: QuotationStatus;
  items: QuotationItem[];
  createdAt: string;
  updatedAt: string;
}

export interface QuotationItemPayload {
  productId: string;
  quantity: string;
  unit: ProductUnit;
  unitPrice: string;
  notes?: string;
}

export interface QuotationUpdatePayload {
  quotationNumber?: string;
  quotationDate: string;
  expectedDeliveryDate?: string;
  transportCharge: string | null;
  otherCharges: string | null;
  discountAmount: string | null;
  notes?: string;
  items: QuotationItemPayload[];
}

export interface QuotationCreatePayload extends QuotationUpdatePayload {
  businessId: string;
  supplierId: string;
}
