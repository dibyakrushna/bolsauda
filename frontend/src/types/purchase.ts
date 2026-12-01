import type { ProductUnit } from "./product";

export type PurchaseStatus =
  | "PENDING"
  | "CONFIRMED"
  | "PARTIALLY_DELIVERED"
  | "DELIVERED"
  | "CANCELLED";

export interface PurchaseItem {
  id: string;
  productId: string;
  productName: string;
  quantity: number | string;
  unit: ProductUnit;
  unitPrice: number | string;
  lineTotal: number | string;
}

export interface Purchase {
  id: string;
  businessId: string;
  supplierId: string;
  supplierName: string;
  quotationId: string | null;
  purchaseNumber: string | null;
  purchaseDate: string;
  expectedDeliveryDate: string | null;
  actualDeliveryDate: string | null;
  totalAmount: number | string;
  notes: string | null;
  status: PurchaseStatus;
  items: PurchaseItem[];
}

export interface PurchaseItemPayload {
  productId: string;
  quantity: string;
  unit: ProductUnit;
  unitPrice: string;
}

export interface PurchaseCreatePayload {
  businessId: string;
  supplierId: string;
  quotationId?: string;
  purchaseNumber?: string;
  purchaseDate: string;
  expectedDeliveryDate?: string;
  notes?: string;
  items: PurchaseItemPayload[];
}

export interface PurchaseUpdatePayload {
  expectedDeliveryDate?: string;
  notes?: string;
}
