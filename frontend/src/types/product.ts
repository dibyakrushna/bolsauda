export const PRODUCT_UNITS = [
  "BAG",
  "KG",
  "GRAM",
  "TON",
  "QUINTAL",
  "PIECE",
  "BOX",
  "PACKET",
  "LITRE",
  "METER",
  "CUBIC_FEET",
  "LOAD",
] as const;

export type ProductUnit = (typeof PRODUCT_UNITS)[number];

export const PRODUCT_UNIT_LABELS: Record<ProductUnit, string> = {
  BAG: "Bag",
  KG: "Kilogram (kg)",
  GRAM: "Gram (g)",
  TON: "Ton",
  QUINTAL: "Quintal",
  PIECE: "Piece",
  BOX: "Box",
  PACKET: "Packet",
  LITRE: "Litre",
  METER: "Meter",
  CUBIC_FEET: "Cubic Feet",
  LOAD: "Load",
};

export interface Product {
  id: string;
  productName: string;
  businessId: string;
  businessName: string;
  category: string | null;
  sku: string | null;
  unit: ProductUnit;
  description: string | null;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface ProductFormPayload {
  productName: string;
  category?: string;
  sku?: string;
  unit: ProductUnit;
  description?: string;
}

export interface ProductCreatePayload extends ProductFormPayload {
  businessId: string;
}
