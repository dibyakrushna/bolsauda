import type { Product } from "../types/product";
import type { Purchase } from "../types/purchase";
import type { Quotation, QuotationStatus } from "../types/quotation";
import type { Supplier } from "../types/supplier";

export interface DashboardMetrics {
  totalQuotations: number;
  pendingQuotations: number;
  confirmedQuotations: number;
  rejectedOrExpiredQuotations: number;
  incompleteQuotations: number;
  totalSuppliers: number;
  activeSuppliers: number;
  inactiveSuppliers: number;
  totalProducts: number;
  activeProducts: number;
  inactiveProducts: number;
  distinctProductCategories: number;
  totalPurchases: number;
  pendingDeliveries: number;
  deliveredPurchases: number;
  cancelledPurchases: number;
  totalPurchaseValue: number | null;
}

export interface MonthlyProcurementPoint {
  monthKey: string;
  label: string;
  purchaseValue: number;
  purchaseCount: number;
  quotationCount: number;
}

export interface MonthlyProcurementAnalytics {
  points: MonthlyProcurementPoint[];
  totalPurchaseValue: number;
  totalQuotations: number;
  totalPurchases: number;
}

export interface PendingDeliveryAlert {
  purchase: Purchase;
  isOverdue: boolean;
}

export interface IncompleteQuotationAlert {
  quotation: Quotation;
  missingFields: string[];
}

export interface AttentionRequiredSummary {
  draftQuotations: Quotation[];
  pendingDeliveries: PendingDeliveryAlert[];
  incompleteQuotations: IncompleteQuotationAlert[];
  overdueDeliveriesCount: number;
}

const PENDING_DELIVERY_STATUSES = new Set<Purchase["status"]>([
  "PENDING",
  "CONFIRMED",
  "PARTIALLY_DELIVERED",
]);

function parseSortTimestamp(primary?: string | null, fallback?: string | null): number {
  const candidates = [primary, fallback];
  for (const raw of candidates) {
    if (!raw) continue;
    const timestamp = Date.parse(raw);
    if (!Number.isNaN(timestamp)) {
      return timestamp;
    }
  }
  return 0;
}

function extractMonthKey(rawDate?: string | null): string | null {
  if (!rawDate) return null;
  const trimmed = rawDate.trim();
  const match = /^(\d{4})-(\d{2})/.exec(trimmed);
  if (match) {
    const year = Number(match[1]);
    const month = Number(match[2]);
    if (month >= 1 && month <= 12 && year >= 1900 && year <= 2200) {
      return `${match[1]}-${match[2]}`;
    }
  }
  const parsed = new Date(trimmed);
  if (Number.isNaN(parsed.getTime())) {
    return null;
  }
  const monthStr = String(parsed.getUTCMonth() + 1).padStart(2, "0");
  return `${parsed.getUTCFullYear()}-${monthStr}`;
}

function formatMonthLabel(monthKey: string): string {
  const match = /^(\d{4})-(\d{2})$/.exec(monthKey);
  if (!match) return monthKey;
  const utcDate = new Date(Date.UTC(Number(match[1]), Number(match[2]) - 1, 1));
  return new Intl.DateTimeFormat("en-IN", {
    month: "short",
    year: "2-digit",
    timeZone: "UTC",
  }).format(utcDate);
}

function toLocalIsoDate(now = new Date()): string {
  const year = now.getFullYear();
  const month = String(now.getMonth() + 1).padStart(2, "0");
  const day = String(now.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

export function getQuotationMissingFields(quotation: Quotation): string[] {
  const missing: string[] = [];
  if (!quotation.totalAmountComplete || quotation.totalAmount === null) {
    missing.push("Incomplete charges");
  }
  if (!quotation.quotationNumber?.trim()) {
    missing.push("Quote #");
  }
  if (!quotation.expectedDeliveryDate) {
    missing.push("Delivery date");
  }
  if (!quotation.quotationDate) {
    missing.push("Quote date");
  }
  return missing;
}

/**
 * Computes real procurement KPIs from business-scoped backend records.
 * Returns null for totalPurchaseValue when no non-cancelled purchase has a recorded total.
 */
export function computeDashboardMetrics(data: {
  quotations: Quotation[];
  suppliers: Supplier[];
  products: Product[];
  purchases: Purchase[];
}): DashboardMetrics {
  const { quotations, suppliers, products, purchases } = data;

  let pendingQuotations = 0;
  let confirmedQuotations = 0;
  let rejectedOrExpiredQuotations = 0;
  let incompleteQuotations = 0;

  for (const quotation of quotations) {
    if (quotation.status === "DRAFT") {
      pendingQuotations += 1;
    } else if (quotation.status === "CONFIRMED") {
      confirmedQuotations += 1;
    } else if (quotation.status === "REJECTED" || quotation.status === "EXPIRED") {
      rejectedOrExpiredQuotations += 1;
    }
    if (getQuotationMissingFields(quotation).length > 0) {
      incompleteQuotations += 1;
    }
  }

  let activeSuppliers = 0;
  for (const supplier of suppliers) {
    if (supplier.active) {
      activeSuppliers += 1;
    }
  }

  let activeProducts = 0;
  const categories = new Set<string>();
  for (const product of products) {
    if (product.active) {
      activeProducts += 1;
    }
    const cleanCategory = product.category?.trim().toLowerCase();
    if (cleanCategory) {
      categories.add(cleanCategory);
    }
  }

  let pendingDeliveries = 0;
  let deliveredPurchases = 0;
  let cancelledPurchases = 0;
  let purchaseValueSum = 0;
  let hasKnownPurchaseValue = false;

  for (const purchase of purchases) {
    if (purchase.status === "CANCELLED") {
      cancelledPurchases += 1;
      continue;
    }
    if (purchase.status === "DELIVERED") {
      deliveredPurchases += 1;
    } else if (PENDING_DELIVERY_STATUSES.has(purchase.status)) {
      pendingDeliveries += 1;
    }

    if (purchase.totalAmount !== null && purchase.totalAmount !== undefined) {
      const amount = Number(purchase.totalAmount);
      if (Number.isFinite(amount)) {
        purchaseValueSum += amount;
        hasKnownPurchaseValue = true;
      }
    }
  }

  return {
    totalQuotations: quotations.length,
    pendingQuotations,
    confirmedQuotations,
    rejectedOrExpiredQuotations,
    incompleteQuotations,
    totalSuppliers: suppliers.length,
    activeSuppliers,
    inactiveSuppliers: suppliers.length - activeSuppliers,
    totalProducts: products.length,
    activeProducts,
    inactiveProducts: products.length - activeProducts,
    distinctProductCategories: categories.size,
    totalPurchases: purchases.length,
    pendingDeliveries,
    deliveredPurchases,
    cancelledPurchases,
    totalPurchaseValue: hasKnownPurchaseValue ? purchaseValueSum : null,
  };
}

/**
 * Aggregates real monthly purchase spend (excluding CANCELLED orders) and quotation count
 * grouped strictly by recorded YYYY-MM dates. Never fabricates months with empty activity.
 */
export function computeMonthlyAnalytics(
  data: { quotations: Quotation[]; purchases: Purchase[] },
  maxMonths = 6,
): MonthlyProcurementAnalytics {
  const byMonth = new Map<
    string,
    { purchaseValue: number; purchaseCount: number; quotationCount: number }
  >();

  const ensureBucket = (monthKey: string) => {
    let bucket = byMonth.get(monthKey);
    if (!bucket) {
      bucket = { purchaseValue: 0, purchaseCount: 0, quotationCount: 0 };
      byMonth.set(monthKey, bucket);
    }
    return bucket;
  };

  for (const quotation of data.quotations) {
    const monthKey = extractMonthKey(quotation.quotationDate ?? quotation.createdAt);
    if (!monthKey) continue;
    ensureBucket(monthKey).quotationCount += 1;
  }

  for (const purchase of data.purchases) {
    if (purchase.status === "CANCELLED") continue;
    const monthKey = extractMonthKey(purchase.purchaseDate);
    if (!monthKey) continue;
    const bucket = ensureBucket(monthKey);
    bucket.purchaseCount += 1;
    if (purchase.totalAmount !== null && purchase.totalAmount !== undefined) {
      const amount = Number(purchase.totalAmount);
      if (Number.isFinite(amount)) {
        bucket.purchaseValue += amount;
      }
    }
  }

  const sortedMonthKeys = [...byMonth.keys()].sort((a, b) => a.localeCompare(b));
  const recentKeys = sortedMonthKeys.slice(-maxMonths);

  const points: MonthlyProcurementPoint[] = recentKeys.map((monthKey) => {
    const bucket = byMonth.get(monthKey)!;
    return {
      monthKey,
      label: formatMonthLabel(monthKey),
      purchaseValue: bucket.purchaseValue,
      purchaseCount: bucket.purchaseCount,
      quotationCount: bucket.quotationCount,
    };
  });

  let totalPurchaseValue = 0;
  let totalQuotations = 0;
  let totalPurchases = 0;
  for (const point of points) {
    totalPurchaseValue += point.purchaseValue;
    totalQuotations += point.quotationCount;
    totalPurchases += point.purchaseCount;
  }

  return {
    points,
    totalPurchaseValue,
    totalQuotations,
    totalPurchases,
  };
}

/**
 * Extracts real actionable procurement items needing user review.
 */
export function computeAttentionRequired(
  data: { quotations: Quotation[]; purchases: Purchase[] },
  now = new Date(),
): AttentionRequiredSummary {
  const todayIso = toLocalIsoDate(now);

  const draftQuotations = getRecentQuotations(
    data.quotations.filter((q) => q.status === "DRAFT"),
    data.quotations.length,
  );

  const pendingDeliveries: PendingDeliveryAlert[] = getRecentPurchases(
    data.purchases.filter((p) => PENDING_DELIVERY_STATUSES.has(p.status)),
    data.purchases.length,
  ).map((purchase) => ({
    purchase,
    isOverdue: Boolean(
      purchase.expectedDeliveryDate && purchase.expectedDeliveryDate < todayIso,
    ),
  }));

  const incompleteQuotations: IncompleteQuotationAlert[] = getRecentQuotations(
    data.quotations,
    data.quotations.length,
  )
    .map((quotation) => ({
      quotation,
      missingFields: getQuotationMissingFields(quotation),
    }))
    .filter((entry) => entry.missingFields.length > 0);

  const overdueDeliveriesCount = pendingDeliveries.filter((item) => item.isOverdue).length;

  return {
    draftQuotations,
    pendingDeliveries,
    incompleteQuotations,
    overdueDeliveriesCount,
  };
}

/**
 * Returns the most recent quotations sorted descending by quotationDate, then createdAt.
 */
export function getRecentQuotations(quotations: Quotation[], limit = 5): Quotation[] {
  return [...quotations]
    .sort((a, b) => {
      const diff =
        parseSortTimestamp(b.quotationDate, b.createdAt) -
        parseSortTimestamp(a.quotationDate, a.createdAt);
      if (diff !== 0) return diff;
      return parseSortTimestamp(b.createdAt) - parseSortTimestamp(a.createdAt);
    })
    .slice(0, limit);
}

export type QuotationStatusFilter = "ALL" | QuotationStatus;

/**
 * Filters quotations by search text (supplier, quote #, or item names) and status,
 * returning the newest matching rows up to the specified limit.
 */
export function filterQuotations(
  quotations: Quotation[],
  filters: { query?: string; status?: QuotationStatusFilter },
  limit = 5,
): { matches: Quotation[]; totalMatches: number } {
  const normalizedQuery = filters.query?.trim().toLowerCase() ?? "";
  const statusFilter = filters.status ?? "ALL";

  const matched = quotations.filter((quotation) => {
    if (statusFilter !== "ALL" && quotation.status !== statusFilter) {
      return false;
    }
    if (!normalizedQuery) {
      return true;
    }
    const supplierMatch = quotation.supplierName.toLowerCase().includes(normalizedQuery);
    const numberMatch = quotation.quotationNumber?.toLowerCase().includes(normalizedQuery) ?? false;
    const itemMatch =
      Array.isArray(quotation.items) &&
      quotation.items.some((item) => item.productName.toLowerCase().includes(normalizedQuery));
    return supplierMatch || numberMatch || itemMatch;
  });

  const sorted = getRecentQuotations(matched, matched.length);
  return {
    matches: sorted.slice(0, limit),
    totalMatches: sorted.length,
  };
}

/**
 * Returns the most recent purchases sorted descending by purchaseDate.
 */
export function getRecentPurchases(purchases: Purchase[], limit = 5): Purchase[] {
  return [...purchases]
    .sort((a, b) => parseSortTimestamp(b.purchaseDate) - parseSortTimestamp(a.purchaseDate))
    .slice(0, limit);
}

/**
 * Generates a time-of-day personalized greeting using the signed-in user's name.
 */
export function getGreeting(fullName?: string | null, now = new Date()): string {
  const hour = now.getHours();
  let prefix = "Good evening";
  if (hour < 12) {
    prefix = "Good morning";
  } else if (hour < 17) {
    prefix = "Good afternoon";
  }
  const cleanName = fullName?.trim();
  if (!cleanName) {
    return prefix;
  }
  return `${prefix}, ${cleanName}`;
}

/**
 * Formats today's full calendar date for the dashboard header.
 */
export function formatDashboardDate(now = new Date()): string {
  return new Intl.DateTimeFormat("en-IN", {
    weekday: "long",
    day: "numeric",
    month: "long",
    year: "numeric",
  }).format(now);
}

/**
 * Formats ISO YYYY-MM-DD or timestamp strings safely for compact table display.
 */
export function formatShortDate(rawDate?: string | null, fallback = "Not set"): string {
  if (!rawDate) {
    return fallback;
  }
  const isoDateMatch = /^(\d{4})-(\d{2})-(\d{2})$/.exec(rawDate.trim());
  if (isoDateMatch) {
    const year = Number(isoDateMatch[1]);
    const month = Number(isoDateMatch[2]) - 1;
    const day = Number(isoDateMatch[3]);
    const utcDate = new Date(Date.UTC(year, month, day));
    return new Intl.DateTimeFormat("en-IN", {
      day: "2-digit",
      month: "short",
      year: "numeric",
      timeZone: "UTC",
    }).format(utcDate);
  }
  const parsed = new Date(rawDate);
  if (Number.isNaN(parsed.getTime())) {
    return rawDate;
  }
  return new Intl.DateTimeFormat("en-IN", {
    day: "2-digit",
    month: "short",
    year: "numeric",
  }).format(parsed);
}
