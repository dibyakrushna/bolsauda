import type {
  QuotationComparisonResponse,
  SupplierQuotationComparison,
} from "../types/comparison";
import { formatInr } from "./formatters";

export interface ComparisonSummaryCards {
  lowestUnitPriceRow: SupplierQuotationComparison | null;
  lowestLandedCostRow: SupplierQuotationComparison | null;
}

/**
 * Resolves the Lowest Unit Price and verified Lowest Landed Cost rows separately.
 * Never returns a landed-cost winner when fairComparisonAvailable is false.
 */
export function getComparisonSummaryCards(
  comparison: QuotationComparisonResponse | null | undefined,
): ComparisonSummaryCards {
  if (!comparison) {
    return { lowestUnitPriceRow: null, lowestLandedCostRow: null };
  }

  const lowestUnitPriceRow = comparison.lowestUnitPriceQuotationId
    ? comparison.comparisons.find(
        (item) => item.quotationId === comparison.lowestUnitPriceQuotationId,
      ) ?? null
    : null;

  const lowestLandedCostRow =
    comparison.fairComparisonAvailable && comparison.lowestLandedCostQuotationId
      ? comparison.comparisons.find(
          (item) => item.quotationId === comparison.lowestLandedCostQuotationId,
        ) ?? null
      : null;

  return { lowestUnitPriceRow, lowestLandedCostRow };
}

/**
 * Formats an optional currency field cleanly without converting unknown values to zero.
 */
export function formatOptionalCharge(
  value: number | string | null | undefined,
  emptyLabel = "—",
): string {
  if (value === null || value === undefined || value === "") {
    return emptyLabel;
  }
  return formatInr(value, emptyLabel);
}
