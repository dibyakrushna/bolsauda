import type { ProductUnit } from "./product";

export interface SupplierQuotationComparison {
  quotationId: string;
  supplierId: string;
  supplierName: string;
  quotationNumber: string | null;
  specification: string | null;
  quotedQuantity: number | string;
  unit: ProductUnit;
  unitPrice: number | string;
  subtotal: number | string;
  transportCharge: number | string | null;
  loadingCharge: number | string | null;
  unloadingCharge: number | string | null;
  otherCharges: number | string | null;
  discountAmount: number | string | null;
  gstPercent: number | string | null;
  gstAmount: number | string | null;
  allocatedTotalAmount: number | string | null;
  effectiveLandedUnitCost: number | string | null;
  quotationSubtotal: number | string;
  totalAmount: number | string | null;
  totalAmountComplete: boolean;
  multiItemQuotation: boolean;
  quotationItemCount: number;
  notes: string | null;
  quotationDate: string;
  expectedDeliveryDate: string | null;
}

export interface QuotationComparisonResponse {
  productId: string;
  productName: string;
  productCategory: string | null;
  productSpecification: string | null;
  requestedQuantity: number | string | null;
  unit: ProductUnit;
  lowestUnitPriceQuotationId: string | null;
  lowestLandedCostQuotationId: string | null;
  fairComparisonAvailable: boolean;
  hasDifferentQuantities: boolean;
  hasIncompleteQuotations: boolean;
  hasMixedGstTreatment: boolean;
  hasSpecificationMismatch: boolean;
  excludedIncompatibleUnitCount: number;
  allocationMethodology: string;
  warnings: string[];
  comparisons: SupplierQuotationComparison[];
}
