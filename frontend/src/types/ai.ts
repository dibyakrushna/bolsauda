import type { ProductUnit } from "./product";
import type { Quotation } from "./quotation";

export interface AiVoiceTranscriptionResponse {
  text: string;
  detectedLanguage: string | null;
  provider: string | null;
}

export interface AiExtractedQuotationItemResponse {
  productName: string | null;
  category?: string | null;
  brand?: string | null;
  qualitySpecification?: string | null;
  quantity: number | string | null;
  unit: ProductUnit | null;
  unitPrice: number | string | null;
}

export interface AiExtractedQuotationResponse {
  supplierName: string | null;
  proprietorName?: string | null;
  enterpriseName?: string | null;
  supplierPhone?: string | null;
  quotationNumber: string | null;
  quotationDate: string | null;
  expectedDeliveryDate: string | null;
  transportCharge: number | string | null;
  loadingCharge?: number | string | null;
  unloadingCharge?: number | string | null;
  otherCharges: number | string | null;
  discountAmount: number | string | null;
  gstPercent?: number | string | null;
  taxAmount?: number | string | null;
  paymentTerms?: string | null;
  validityDays?: number | null;
  validityText?: string | null;
  notes: string | null;
  items: AiExtractedQuotationItemResponse[];
  warnings: string[];
}

export interface AiVoiceQuotationExtractionResponse {
  transcription: AiVoiceTranscriptionResponse;
  quotation: AiExtractedQuotationResponse;
  warnings: string[];
}

export type AiRecordStatus = "EXISTING" | "NEW" | "POSSIBLE_DUPLICATE" | "MISSING_INFO";
export type AiRecordAction = "REUSE" | "CREATE";

export interface AiMatchCandidate {
  id: string;
  name: string;
  score: number;
}

export interface AiRecordEntityCheck {
  status: AiRecordStatus;
  matchedId: string | null;
  matchedName: string | null;
  reason: string;
  missingFields: string[];
  candidates: AiMatchCandidate[];
}

export interface AiRecordCheckItemRequest {
  selectedProductId?: string;
  productName?: string;
  category?: string;
  sku?: string;
  unit?: ProductUnit;
  qualitySpecification?: string;
  quantity?: number | string | null;
  unitPrice?: number | string | null;
}

export interface AiRecordCheckRequest {
  businessId?: string;
  buyerBusinessName?: string;
  buyerBusinessType?: string;
  selectedSupplierId?: string;
  supplierName?: string;
  proprietorName?: string;
  enterpriseName?: string;
  supplierPhone?: string;
  items: AiRecordCheckItemRequest[];
}

export interface AiRecordCheckResponse {
  businessCheck: AiRecordEntityCheck;
  supplierCheck: AiRecordEntityCheck;
  items: Array<{
    index: number;
    productCheck: AiRecordEntityCheck;
  }>;
  canApproveAndCreate: boolean;
  warnings: string[];
}

export interface AiApproveCreateRequest {
  approved: boolean;
  business: {
    action: AiRecordAction;
    existingBusinessId?: string;
    confirmedCreate?: boolean;
    businessName?: string;
    businessType?: string;
    phoneNumber?: string;
    city?: string;
    state?: string;
  };
  supplier: {
    action: AiRecordAction;
    existingSupplierId?: string;
    allowDuplicateOverride?: boolean;
    supplierName?: string;
    proprietorName?: string;
    enterpriseName?: string;
    phoneNumber?: string;
    city?: string;
    notes?: string;
  };
  quotationNumber?: string;
  quotationDate?: string;
  expectedDeliveryDate?: string;
  transportCharge: string | null;
  loadingCharge: string | null;
  unloadingCharge: string | null;
  loadingUnloadingCharge: string | null;
  otherCharges: string | null;
  discountAmount: string | null;
  gstPercent: string | null;
  taxAmount: string | null;
  paymentTerms?: string;
  validityText?: string;
  notes?: string;
  items: Array<{
    action: AiRecordAction;
    existingProductId?: string;
    allowDuplicateOverride?: boolean;
    productName?: string;
    category?: string;
    sku?: string;
    brand?: string;
    qualitySpecification?: string;
    quantity: string;
    unit: ProductUnit;
    unitPrice: string;
    notes?: string;
  }>;
}

export interface AiApproveCreateResponse {
  quotation: Quotation;
  businessId: string;
  businessName: string;
  businessCreated: boolean;
  supplierId: string;
  supplierName: string;
  supplierCreated: boolean;
  createdProductIds: string[];
  reusedProductIds: string[];
}
