import type {
  AiApproveCreateRequest,
  AiExtractedQuotationResponse,
  AiRecordCheckRequest,
  AiRecordCheckResponse,
} from "../types/ai";
import { PRODUCT_UNITS, type Product, type ProductUnit } from "../types/product";
import type { QuotationCreatePayload } from "../types/quotation";
import type { Supplier } from "../types/supplier";

export interface VoiceQuotationItemDraft {
  extractedProductName: string | null;
  productId: string;
  productName?: string;
  category?: string;
  sku?: string;
  brand?: string;
  qualitySpecification?: string;
  allowDuplicateOverride?: boolean;
  quantity: string;
  unit: ProductUnit;
  unitPrice: string;
  notes: string;
}

export interface VoiceQuotationDraft {
  extractedSupplierName: string | null;
  buyerBusinessMode?: "existing" | "create";
  buyerBusinessName?: string;
  buyerBusinessType?: string;
  buyerBusinessConfirmedCreate?: boolean;
  supplierId: string;
  supplierName?: string;
  supplierPhone?: string;
  supplierAllowDuplicateOverride?: boolean;
  proprietorName?: string;
  enterpriseName?: string;
  quotationNumber: string;
  quotationDate: string;
  expectedDeliveryDate: string;
  paymentTerms?: string;
  validityText?: string;
  transportCharge: string;
  loadingCharge?: string;
  unloadingCharge?: string;
  loadingUnloadingCharge?: string;
  otherCharges: string;
  discountAmount: string;
  gstPercent?: string;
  taxAmount?: string;
  notes: string;
  items: VoiceQuotationItemDraft[];
}

export interface ValidatedVoiceQuotationItem {
  productId: string;
  quantity: number;
  unit: ProductUnit;
  unitPrice: number;
  notes?: string;
}

export interface ValidatedVoiceQuotationPayload {
  businessId: string;
  supplierId: string;
  quotationNumber?: string;
  quotationDate: string;
  expectedDeliveryDate?: string;
  transportCharge: number | null;
  otherCharges: number | null;
  discountAmount: number | null;
  notes?: string;
  items: ValidatedVoiceQuotationItem[];
}

export type DraftValidationResult =
  | { valid: true; payload: ValidatedVoiceQuotationPayload }
  | { valid: false; error: string };

const DECIMAL_4_RE = /^\d+(\.\d{1,4})?$/;
const DECIMAL_2_RE = /^\d+(\.\d{1,2})?$/;

export function getTodayIsoDate(): string {
  return new Date().toISOString().slice(0, 10);
}

export function normalizeName(value: string): string {
  return value.trim().toLowerCase().replace(/\s+/g, " ");
}

function stripParenthetical(value: string): string {
  return value.replace(/\([^)]*\)/g, " ").trim();
}

function compactAlnum(value: string): string {
  return value.toLowerCase().replace(/[^a-z0-9]/g, "");
}

function tokenizeAlnum(value: string): string[] {
  return value
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, " ")
    .trim()
    .split(/\s+/)
    .filter(Boolean);
}

export function normalizePhoneDigits(phone: string): string {
  const digits = phone.replace(/\D/g, "");
  if (digits.length === 12 && digits.startsWith("91")) {
    return digits.slice(2);
  }
  return digits;
}

export function findDuplicateSupplier(
  supplierName: string,
  phoneNumber: string,
  suppliers: Supplier[],
): Supplier | null {
  const targetName = normalizeName(supplierName);
  const targetPhone = normalizePhoneDigits(phoneNumber);

  return (
    suppliers.find((s) => {
      if (targetName && normalizeName(s.supplierName) === targetName) {
        return true;
      }
      if (targetPhone && normalizePhoneDigits(s.phoneNumber) === targetPhone) {
        return true;
      }
      return false;
    }) ?? null
  );
}

export function findDuplicateProduct(
  productName: string,
  sku: string | undefined,
  products: Product[],
): Product | null {
  const targetName = normalizeName(productName);
  const targetSku = (sku ?? "").trim().toUpperCase();

  return (
    products.find((p) => {
      if (targetName && normalizeName(p.productName) === targetName) {
        return true;
      }
      if (targetSku && p.sku && p.sku.trim().toUpperCase() === targetSku) {
        return true;
      }
      return false;
    }) ?? null
  );
}

function isProductUnit(value: unknown): value is ProductUnit {
  return typeof value === "string" && (PRODUCT_UNITS as readonly string[]).includes(value);
}

export function findExactUniqueMatchId<T>(
  extractedName: string | null | undefined,
  records: T[],
  getId: (record: T) => string,
  getName: (record: T) => string,
): string {
  if (!extractedName || !extractedName.trim()) {
    return "";
  }
  const normalizedTarget = normalizeName(extractedName);
  const matches = records.filter((record) => normalizeName(getName(record)) === normalizedTarget);
  return matches.length === 1 ? getId(matches[0]) : "";
}

/**
 * Matches an extracted name against business catalog records without guessing when
 * ambiguous: tries exact normalized match, then parenthetical-stripped compact match,
 * then unique token-subset containment (handles specs like "Cement UltraTech (OPC 53)").
 */
export function findBestUniqueMatchId<T>(
  extractedName: string | null | undefined,
  records: T[],
  getId: (record: T) => string,
  getName: (record: T) => string,
): string {
  if (!extractedName || !extractedName.trim()) {
    return "";
  }

  const normalizedTarget = normalizeName(extractedName);
  const exactMatches = records.filter(
    (record) => normalizeName(getName(record)) === normalizedTarget,
  );
  if (exactMatches.length === 1) {
    return getId(exactMatches[0]);
  }
  if (exactMatches.length > 1) {
    return "";
  }

  const coreTargetCompact = compactAlnum(stripParenthetical(extractedName));
  if (coreTargetCompact) {
    const compactMatches = records.filter(
      (record) => compactAlnum(getName(record)) === coreTargetCompact,
    );
    if (compactMatches.length === 1) {
      return getId(compactMatches[0]);
    }
  }

  const extractedFullCompact = compactAlnum(extractedName);
  const extractedTokenSet = new Set(tokenizeAlnum(extractedName));
  if (extractedTokenSet.size > 0) {
    const tokenMatches = records.filter((record) => {
      const recordTokens = tokenizeAlnum(getName(record));
      if (recordTokens.length === 0) {
        return false;
      }
      if (recordTokens.every((token) => extractedTokenSet.has(token))) {
        return true;
      }
      const recordCompact = compactAlnum(getName(record));
      return recordCompact.length >= 4 && extractedFullCompact.includes(recordCompact);
    });
    if (tokenMatches.length === 1) {
      return getId(tokenMatches[0]);
    }
  }

  return "";
}

function toInputDecimal(value: number | string | null | undefined): string {
  if (value === null || value === undefined || value === "") {
    return "";
  }
  return String(value);
}

export function createEmptyItemDraft(defaultUnit: ProductUnit = "BAG"): VoiceQuotationItemDraft {
  return {
    extractedProductName: null,
    productId: "",
    productName: "",
    brand: "",
    qualitySpecification: "",
    quantity: "",
    unit: defaultUnit,
    unitPrice: "",
    notes: "",
  };
}

export function normalizeGstPercentInput(value: number | string | null | undefined): string {
  if (value === null || value === undefined || value === "") {
    return "";
  }
  const cleaned = String(value)
    .trim()
    .replace(/%|percent|pct|gst/gi, "")
    .trim();
  if (!cleaned) {
    return "";
  }
  const num = Number(cleaned);
  if (!Number.isFinite(num) || num < 0) {
    return cleaned;
  }
  if (num > 0 && num < 1) {
    return String(Number((num * 100).toFixed(2)));
  }
  return cleaned;
}

export function createEmptyDraft(defaultUnit: ProductUnit = "BAG"): VoiceQuotationDraft {
  return {
    extractedSupplierName: null,
    buyerBusinessMode: "existing",
    buyerBusinessName: "",
    buyerBusinessType: "Hardware & Construction Materials",
    buyerBusinessConfirmedCreate: false,
    supplierId: "",
    supplierName: "",
    supplierPhone: "",
    supplierAllowDuplicateOverride: false,
    proprietorName: "",
    enterpriseName: "",
    quotationNumber: "",
    quotationDate: "",
    expectedDeliveryDate: "",
    paymentTerms: "",
    validityText: "",
    transportCharge: "",
    loadingCharge: "",
    unloadingCharge: "",
    loadingUnloadingCharge: "",
    otherCharges: "",
    discountAmount: "",
    gstPercent: "",
    taxAmount: "",
    notes: "",
    items: [createEmptyItemDraft(defaultUnit)],
  };
}

export function buildDraftFromExtraction(
  extraction: AiExtractedQuotationResponse,
  suppliers: Supplier[],
  products: Product[],
): VoiceQuotationDraft {
  const extractedPhoneDigits = normalizePhoneDigits(extraction.supplierPhone ?? "");
  const phoneMatchedSuppliers = extractedPhoneDigits
    ? suppliers.filter((s) => normalizePhoneDigits(s.phoneNumber) === extractedPhoneDigits)
    : [];
  const supplierId =
    phoneMatchedSuppliers.length === 1
      ? phoneMatchedSuppliers[0].id
      : findBestUniqueMatchId(
          extraction.supplierName,
          suppliers,
          (s) => s.id,
          (s) => s.supplierName,
        );
  const matchedSupplier = suppliers.find((s) => s.id === supplierId);

  const extractedItems = extraction.items ?? [];
  const items: VoiceQuotationItemDraft[] =
    extractedItems.length > 0
      ? extractedItems.map((item) => {
          const matchedProductId = findBestUniqueMatchId(
            item.productName,
            products,
            (p) => p.id,
            (p) => p.productName,
          );
          const matchedProduct = products.find((p) => p.id === matchedProductId);
          const resolvedUnit: ProductUnit = isProductUnit(item.unit)
            ? item.unit
            : matchedProduct?.unit ?? "BAG";

          return {
            extractedProductName: item.productName ?? null,
            productId: matchedProductId,
            productName: matchedProduct?.productName ?? item.productName ?? "",
            category: item.category ?? matchedProduct?.category ?? "",
            sku: matchedProduct?.sku ?? "",
            brand: item.brand ?? "",
            qualitySpecification: item.qualitySpecification ?? "",
            allowDuplicateOverride: false,
            quantity: toInputDecimal(item.quantity),
            unit: resolvedUnit,
            unitPrice: toInputDecimal(item.unitPrice),
            notes: "",
          };
        })
      : [createEmptyItemDraft()];

  const resolvedValidityText =
    extraction.validityText?.trim() ||
    (extraction.validityDays !== null && extraction.validityDays !== undefined
      ? `${extraction.validityDays} days`
      : "");

  return {
    extractedSupplierName: extraction.supplierName ?? null,
    buyerBusinessMode: "existing",
    buyerBusinessName: "",
    buyerBusinessType: "Hardware & Construction Materials",
    buyerBusinessConfirmedCreate: false,
    supplierId,
    supplierName: matchedSupplier?.supplierName ?? extraction.supplierName ?? "",
    supplierPhone: extraction.supplierPhone ?? matchedSupplier?.phoneNumber ?? "",
    supplierAllowDuplicateOverride: false,
    proprietorName: extraction.proprietorName ?? matchedSupplier?.contactPerson ?? "",
    enterpriseName: extraction.enterpriseName ?? "",
    quotationNumber: extraction.quotationNumber ?? "",
    quotationDate: extraction.quotationDate ?? "",
    expectedDeliveryDate: extraction.expectedDeliveryDate ?? "",
    paymentTerms: extraction.paymentTerms ?? "",
    validityText: resolvedValidityText,
    transportCharge: toInputDecimal(extraction.transportCharge),
    loadingCharge: toInputDecimal(extraction.loadingCharge),
    unloadingCharge: toInputDecimal(extraction.unloadingCharge),
    loadingUnloadingCharge: "",
    otherCharges: toInputDecimal(extraction.otherCharges),
    discountAmount: toInputDecimal(extraction.discountAmount),
    gstPercent: normalizeGstPercentInput(extraction.gstPercent),
    taxAmount: toInputDecimal(extraction.taxAmount),
    notes: extraction.notes ?? "",
    items,
  };
}

/**
 * Re-matches supplier and product IDs against a newly loaded business catalog while
 * keeping user-edited header fields, quantities, prices, and charges intact.
 */
export function rematchDraftToCatalog(
  draft: VoiceQuotationDraft,
  suppliers: Supplier[],
  products: Product[],
): VoiceQuotationDraft {
  const supplierId = findBestUniqueMatchId(
    draft.supplierName || draft.extractedSupplierName,
    suppliers,
    (s) => s.id,
    (s) => s.supplierName,
  );
  const matchedSupplier = suppliers.find((s) => s.id === supplierId);

  return {
    ...draft,
    supplierId,
    proprietorName: matchedSupplier?.contactPerson || draft.proprietorName || "",
    items: draft.items.map((row) => {
      const productId = findBestUniqueMatchId(
        row.productName || row.extractedProductName,
        products,
        (p) => p.id,
        (p) => p.productName,
      );
      const matchedProduct = products.find((p) => p.id === productId);
      return {
        ...row,
        productId,
        unit: matchedProduct ? matchedProduct.unit : row.unit,
      };
    }),
  };
}

export function resolveEffectiveQuotationDate(
  quotationDate: string,
  fallbackIso = getTodayIsoDate(),
): string {
  const trimmed = quotationDate.trim();
  return trimmed !== "" ? trimmed : fallbackIso;
}

export function resolveCombinedOtherChargesString(
  otherCharges: string,
  loadingUnloadingCharge?: string,
  loadingCharge?: string,
  unloadingCharge?: string,
): string | null {
  const values = [otherCharges, loadingUnloadingCharge, loadingCharge, unloadingCharge]
    .map((v) => (v ?? "").trim())
    .filter((v) => v !== "");
  if (values.length === 0) {
    return null;
  }
  if (values.length === 1) {
    return values[0];
  }
  const sum = values.reduce((acc, raw) => acc + Number(raw), 0);
  return sum.toFixed(2);
}

export function validateVoiceQuotationDraft(
  businessId: string | undefined,
  draft: VoiceQuotationDraft,
): DraftValidationResult {
  if (!businessId) {
    return { valid: false, error: "Please select a business before saving." };
  }
  if (!draft.supplierId) {
    return {
      valid: false,
      error: "Please match or create a supplier for the selected business.",
    };
  }

  const effectiveQuotationDate = resolveEffectiveQuotationDate(draft.quotationDate);
  if (draft.expectedDeliveryDate && draft.expectedDeliveryDate < effectiveQuotationDate) {
    return {
      valid: false,
      error: draft.quotationDate.trim()
        ? "Expected delivery date cannot be before quotation date."
        : "Expected delivery date cannot be before today's record date. Enter the original quotation date if saving an earlier quote.",
    };
  }

  const chargeFields = [
    { label: "Transport charge", raw: draft.transportCharge.trim() },
    { label: "Loading charge", raw: (draft.loadingCharge ?? "").trim() },
    { label: "Unloading charge", raw: (draft.unloadingCharge ?? "").trim() },
    { label: "Loading / Unloading charge", raw: (draft.loadingUnloadingCharge ?? "").trim() },
    { label: "Other charges", raw: draft.otherCharges.trim() },
    { label: "Discount amount", raw: draft.discountAmount.trim() },
    { label: "Tax", raw: (draft.taxAmount ?? "").trim() },
  ];
  for (const field of chargeFields) {
    if (field.raw !== "" && !DECIMAL_2_RE.test(field.raw)) {
      return {
        valid: false,
        error: `${field.label} must be a non-negative decimal with up to 2 decimal places.`,
      };
    }
  }

  const gstRaw = (draft.gstPercent ?? "").trim();
  if (gstRaw !== "" && (!DECIMAL_2_RE.test(gstRaw) || Number(gstRaw) > 100)) {
    return {
      valid: false,
      error: "GST percentage must be between 0 and 100 (e.g. 18 for 18%).",
    };
  }

  if (draft.items.length === 0) {
    return { valid: false, error: "At least one quotation item is required." };
  }

  const seenProducts = new Set<string>();
  const validatedItems: ValidatedVoiceQuotationItem[] = [];

  for (let i = 0; i < draft.items.length; i += 1) {
    const row = draft.items[i];
    if (!row.productId) {
      return { valid: false, error: `Item ${i + 1}: Please select or create a matching product.` };
    }
    if (seenProducts.has(row.productId)) {
      return {
        valid: false,
        error: "Duplicate products are not allowed in a single quotation.",
      };
    }
    seenProducts.add(row.productId);

    const qty = row.quantity.trim();
    if (!DECIMAL_4_RE.test(qty) || Number(qty) <= 0) {
      return {
        valid: false,
        error: `Item ${i + 1}: Quantity must be greater than zero (up to 4 decimals).`,
      };
    }

    if (!isProductUnit(row.unit)) {
      return { valid: false, error: `Item ${i + 1}: Please select a valid unit.` };
    }

    const price = row.unitPrice.trim();
    if (!DECIMAL_2_RE.test(price)) {
      return {
        valid: false,
        error: `Item ${i + 1}: Unit price must be a non-negative decimal with up to 2 decimals.`,
      };
    }

    validatedItems.push({
      productId: row.productId,
      quantity: Number(qty),
      unit: row.unit,
      unitPrice: Number(price),
      notes: row.notes.trim() || undefined,
    });
  }

  const parseNullableMoney = (raw: string): number | null => {
    const trimmed = raw.trim();
    return trimmed === "" ? null : Number(trimmed);
  };

  const resolvedOtherStr = resolveCombinedOtherChargesString(
    draft.otherCharges,
    draft.loadingUnloadingCharge,
    draft.loadingCharge,
    draft.unloadingCharge,
  );

  return {
    valid: true,
    payload: {
      businessId,
      supplierId: draft.supplierId,
      quotationNumber: draft.quotationNumber.trim() || undefined,
      quotationDate: effectiveQuotationDate,
      expectedDeliveryDate: draft.expectedDeliveryDate || undefined,
      transportCharge: parseNullableMoney(draft.transportCharge),
      otherCharges: resolvedOtherStr === null ? null : Number(resolvedOtherStr),
      discountAmount: parseNullableMoney(draft.discountAmount),
      notes: draft.notes.trim() || undefined,
      items: validatedItems,
    },
  };
}

/**
 * Converts a validated draft into the exact Spring Boot {@link QuotationCreatePayload} DTO
 * expected by POST /api/quotations, keeping decimal strings exact, preserving null for
 * unknown charges, and omitting any AI-calculated totals so Spring Boot computes totals.
 */
export function buildQuotationCreatePayload(
  businessId: string,
  draft: VoiceQuotationDraft,
): QuotationCreatePayload {
  const nullableDecimalString = (raw: string | undefined): string | null => {
    const trimmed = (raw ?? "").trim();
    return trimmed === "" ? null : trimmed;
  };

  return {
    businessId,
    supplierId: draft.supplierId,
    quotationNumber: draft.quotationNumber.trim() || undefined,
    quotationDate: resolveEffectiveQuotationDate(draft.quotationDate),
    expectedDeliveryDate: draft.expectedDeliveryDate || undefined,
    transportCharge: nullableDecimalString(draft.transportCharge),
    otherCharges: resolveCombinedOtherChargesString(
      draft.otherCharges,
      draft.loadingUnloadingCharge,
      draft.loadingCharge,
      draft.unloadingCharge,
    ),
    discountAmount: nullableDecimalString(draft.discountAmount),
    notes: draft.notes.trim() || undefined,
    items: draft.items.map((row) => ({
      productId: row.productId,
      quantity: row.quantity.trim(),
      unit: row.unit,
      unitPrice: row.unitPrice.trim(),
      notes: row.notes.trim() || undefined,
    })),
  };
}

export function buildRecordCheckRequest(
  businessId: string | undefined,
  draft: VoiceQuotationDraft,
): AiRecordCheckRequest {
  const creatingBusiness = draft.buyerBusinessMode === "create";
  return {
    businessId: creatingBusiness ? undefined : businessId,
    buyerBusinessName: creatingBusiness ? draft.buyerBusinessName?.trim() || undefined : undefined,
    buyerBusinessType: creatingBusiness ? draft.buyerBusinessType?.trim() || undefined : undefined,
    selectedSupplierId: !creatingBusiness && draft.supplierId ? draft.supplierId : undefined,
    supplierName: draft.supplierName?.trim() || undefined,
    proprietorName: draft.proprietorName?.trim() || undefined,
    enterpriseName: draft.enterpriseName?.trim() || undefined,
    supplierPhone: draft.supplierPhone?.trim() || undefined,
    items: draft.items.map((row) => ({
      selectedProductId: !creatingBusiness && row.productId ? row.productId : undefined,
      productName: row.productName?.trim() || undefined,
      category: row.category?.trim() || undefined,
      sku: row.sku?.trim() || undefined,
      unit: row.unit,
      qualitySpecification: row.qualitySpecification?.trim() || undefined,
      quantity: row.quantity.trim() || null,
      unitPrice: row.unitPrice.trim() || null,
    })),
  };
}

export type ApprovalValidationResult =
  | { valid: true; request: AiApproveCreateRequest }
  | { valid: false; error: string };

export function validateApprovalDraft(
  businessId: string | undefined,
  draft: VoiceQuotationDraft,
  checkResult: AiRecordCheckResponse | null,
): ApprovalValidationResult {
  const creatingBusiness = draft.buyerBusinessMode === "create";

  if (creatingBusiness) {
    const newBizName = (draft.buyerBusinessName ?? "").trim();
    const newBizType = (draft.buyerBusinessType ?? "").trim();
    if (!newBizName || !newBizType) {
      return {
        valid: false,
        error: "Enter both Buyer Business Name and Business Type to create a new business.",
      };
    }
    if (!draft.buyerBusinessConfirmedCreate) {
      return {
        valid: false,
        error: "Please confirm that this is your buyer business (not the supplier's enterprise).",
      };
    }
    const enterprise = (draft.enterpriseName ?? "").trim();
    if (enterprise && normalizeName(newBizName) === normalizeName(enterprise)) {
      return {
        valid: false,
        error:
          "Buyer business name matches the supplier's enterprise name. Select your own buyer business instead.",
      };
    }
    if (checkResult?.businessCheck.status === "POSSIBLE_DUPLICATE") {
      return {
        valid: false,
        error: "A similar buyer business already exists. Please select it from the list.",
      };
    }
  } else if (!businessId) {
    return { valid: false, error: "Please select a buyer business before approving." };
  }

  const hasExistingSupplier = !creatingBusiness && Boolean(draft.supplierId);
  if (!hasExistingSupplier) {
    const supName = (draft.supplierName ?? "").trim();
    const supPhone = normalizePhoneDigits(draft.supplierPhone ?? "");
    if (!supName) {
      return { valid: false, error: "Supplier name is required." };
    }
    if (!supPhone) {
      return {
        valid: false,
        error:
          "Supplier phone number is required to create a new supplier (cannot invent missing phone numbers).",
      };
    }
    if (
      checkResult?.supplierCheck.status === "POSSIBLE_DUPLICATE" &&
      !draft.supplierAllowDuplicateOverride
    ) {
      return {
        valid: false,
        error:
          "Possible duplicate supplier detected. Select the matching supplier or confirm creating a new record.",
      };
    }
  }

  const effectiveQuotationDate = resolveEffectiveQuotationDate(draft.quotationDate);
  if (draft.expectedDeliveryDate && draft.expectedDeliveryDate < effectiveQuotationDate) {
    return {
      valid: false,
      error: draft.quotationDate.trim()
        ? "Expected delivery date cannot be before quotation date."
        : "Expected delivery date cannot be before today's record date. Enter the original quotation date if saving an earlier quote.",
    };
  }

  const chargeFields = [
    { label: "Transport charge", raw: draft.transportCharge.trim() },
    { label: "Loading charge", raw: (draft.loadingCharge ?? "").trim() },
    { label: "Unloading charge", raw: (draft.unloadingCharge ?? "").trim() },
    { label: "Loading / Unloading charge", raw: (draft.loadingUnloadingCharge ?? "").trim() },
    { label: "Other charges", raw: draft.otherCharges.trim() },
    { label: "Discount amount", raw: draft.discountAmount.trim() },
    { label: "Tax", raw: (draft.taxAmount ?? "").trim() },
  ];
  for (const field of chargeFields) {
    if (field.raw !== "" && !DECIMAL_2_RE.test(field.raw)) {
      return {
        valid: false,
        error: `${field.label} must be a non-negative decimal with up to 2 decimal places.`,
      };
    }
  }

  const gstRaw = (draft.gstPercent ?? "").trim();
  if (gstRaw !== "" && (!DECIMAL_2_RE.test(gstRaw) || Number(gstRaw) > 100)) {
    return {
      valid: false,
      error: "GST percentage must be between 0 and 100 (e.g. 18 for 18%).",
    };
  }

  if (draft.items.length === 0) {
    return { valid: false, error: "At least one quotation item is required." };
  }

  const seenExistingIds = new Set<string>();
  const seenNewNames = new Set<string>();

  for (let i = 0; i < draft.items.length; i += 1) {
    const row = draft.items[i];
    const isReuse = !creatingBusiness && Boolean(row.productId);
    if (isReuse) {
      if (seenExistingIds.has(row.productId)) {
        return { valid: false, error: "Duplicate products are not allowed in a single quotation." };
      }
      seenExistingIds.add(row.productId);
    } else {
      const pname = (row.productName ?? "").trim();
      if (!pname) {
        return { valid: false, error: `Item ${i + 1}: Product name is required.` };
      }
      const normName = normalizeName(pname);
      if (seenNewNames.has(normName)) {
        return {
          valid: false,
          error: "Duplicate new product names are not allowed in a single quotation.",
        };
      }
      seenNewNames.add(normName);

      const itemCheck = checkResult?.items.find((entry) => entry.index === i)?.productCheck;
      if (itemCheck?.status === "POSSIBLE_DUPLICATE" && !row.allowDuplicateOverride) {
        return {
          valid: false,
          error: `Item ${i + 1}: Possible duplicate product detected. Select the matching product or confirm creating a separate product.`,
        };
      }
    }

    const qty = row.quantity.trim();
    if (!DECIMAL_4_RE.test(qty) || Number(qty) <= 0) {
      return {
        valid: false,
        error: `Item ${i + 1}: Quantity must be greater than zero (up to 4 decimals).`,
      };
    }
    if (!isProductUnit(row.unit)) {
      return { valid: false, error: `Item ${i + 1}: Please select a valid unit.` };
    }
    const price = row.unitPrice.trim();
    if (!DECIMAL_2_RE.test(price)) {
      return {
        valid: false,
        error: `Item ${i + 1}: Unit price must be a non-negative decimal with up to 2 decimals.`,
      };
    }
  }

  const nullableDecimal = (raw: string | undefined): string | null => {
    const trimmed = (raw ?? "").trim();
    return trimmed === "" ? null : trimmed;
  };

  return {
    valid: true,
    request: {
      approved: true,
      business: creatingBusiness
        ? {
            action: "CREATE",
            confirmedCreate: Boolean(draft.buyerBusinessConfirmedCreate),
            businessName: draft.buyerBusinessName?.trim(),
            businessType: draft.buyerBusinessType?.trim(),
          }
        : {
            action: "REUSE",
            existingBusinessId: businessId,
          },
      supplier: hasExistingSupplier
        ? {
            action: "REUSE",
            existingSupplierId: draft.supplierId,
            enterpriseName: draft.enterpriseName?.trim() || undefined,
          }
        : {
            action: "CREATE",
            supplierName: draft.supplierName?.trim(),
            proprietorName: draft.proprietorName?.trim() || undefined,
            enterpriseName: draft.enterpriseName?.trim() || undefined,
            phoneNumber: draft.supplierPhone?.trim(),
            allowDuplicateOverride: Boolean(draft.supplierAllowDuplicateOverride),
          },
      quotationNumber: draft.quotationNumber.trim() || undefined,
      quotationDate: resolveEffectiveQuotationDate(draft.quotationDate),
      expectedDeliveryDate: draft.expectedDeliveryDate || undefined,
      transportCharge: nullableDecimal(draft.transportCharge),
      loadingCharge: nullableDecimal(draft.loadingCharge),
      unloadingCharge: nullableDecimal(draft.unloadingCharge),
      loadingUnloadingCharge: nullableDecimal(draft.loadingUnloadingCharge),
      otherCharges: nullableDecimal(draft.otherCharges),
      discountAmount: nullableDecimal(draft.discountAmount),
      gstPercent: nullableDecimal(draft.gstPercent),
      taxAmount: nullableDecimal(draft.taxAmount),
      paymentTerms: draft.paymentTerms?.trim() || undefined,
      validityText: draft.validityText?.trim() || undefined,
      notes: draft.notes.trim() || undefined,
      items: draft.items.map((row) => ({
        action: !creatingBusiness && row.productId ? "REUSE" : "CREATE",
        existingProductId: !creatingBusiness && row.productId ? row.productId : undefined,
        allowDuplicateOverride: Boolean(row.allowDuplicateOverride),
        productName: row.productName?.trim() || undefined,
        category: row.category?.trim() || undefined,
        sku: row.sku?.trim() || undefined,
        brand: row.brand?.trim() || undefined,
        qualitySpecification: row.qualitySpecification?.trim() || undefined,
        quantity: row.quantity.trim(),
        unit: row.unit,
        unitPrice: row.unitPrice.trim(),
        notes: row.notes.trim() || undefined,
      })),
    },
  };
}
