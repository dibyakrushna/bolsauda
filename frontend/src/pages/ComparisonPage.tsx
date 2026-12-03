import { useCallback, useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { parseApiError } from "../api/authApi";
import { compareProductApi } from "../api/comparisonApi";
import { listProductsApi } from "../api/productApi";
import { ErrorMessage } from "../components/ErrorMessage";
import { LoadingSpinner } from "../components/LoadingSpinner";
import { StatusBadge } from "../components/StatusBadge";
import { EmptyState } from "../components/ui/EmptyState";
import { NoActiveBusinessCard } from "../components/ui/NoActiveBusinessCard";
import { PageHeader } from "../components/ui/PageHeader";
import { useBusiness } from "../context/BusinessContext";
import type { QuotationComparisonResponse, SupplierQuotationComparison } from "../types/comparison";
import type { Product } from "../types/product";
import {
  formatOptionalCharge,
  getComparisonSummaryCards,
} from "../utils/comparisonSummary";
import { formatShortDate } from "../utils/dashboardMetrics";
import { formatInr } from "../utils/formatters";

function renderGstCell(item: SupplierQuotationComparison) {
  if (item.gstAmount !== null && item.gstAmount !== undefined) {
    return (
      <div>
        <div>{formatInr(item.gstAmount)}</div>
        {item.gstPercent !== null && (
          <div className="compare-date">@{item.gstPercent}%</div>
        )}
      </div>
    );
  }
  if (item.gstPercent !== null && item.gstPercent !== undefined) {
    return <span className="incomplete-tag">{item.gstPercent}% (charges unknown)</span>;
  }
  return <span className="compare-muted">Not specified</span>;
}

export function ComparisonPage() {
  const { activeBusiness } = useBusiness();
  const businessId = activeBusiness?.id;

  const [products, setProducts] = useState<Product[]>([]);
  const [selectedProductId, setSelectedProductId] = useState("");
  const [productsLoading, setProductsLoading] = useState(false);

  const [comparison, setComparison] = useState<QuotationComparisonResponse | null>(null);
  const [comparing, setComparing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const loadProducts = useCallback(async () => {
    if (!businessId) return;
    setProductsLoading(true);
    setError(null);
    try {
      const list = await listProductsApi(businessId);
      const activeList = list.filter((p) => p.active);
      setProducts(activeList);
      setSelectedProductId((current) =>
        activeList.some((p) => p.id === current) ? current : activeList[0]?.id ?? "",
      );
    } catch (err) {
      setError(parseApiError(err, "Failed to load products.").message);
    } finally {
      setProductsLoading(false);
    }
  }, [businessId]);

  useEffect(() => {
    setComparison(null);
    if (businessId) {
      void loadProducts();
    } else {
      setProducts([]);
      setSelectedProductId("");
    }
  }, [businessId, loadProducts]);

  const runComparison = useCallback(async () => {
    if (!businessId || !selectedProductId) {
      setComparison(null);
      return;
    }
    setComparing(true);
    setError(null);
    try {
      const data = await compareProductApi(businessId, selectedProductId);
      setComparison(data);
    } catch (err) {
      setComparison(null);
      setError(parseApiError(err, "Failed to compare quotations.").message);
    } finally {
      setComparing(false);
    }
  }, [businessId, selectedProductId]);

  useEffect(() => {
    if (businessId && selectedProductId) {
      void runComparison();
    }
  }, [businessId, selectedProductId, runComparison]);

  if (!activeBusiness) {
    return (
      <NoActiveBusinessCard moduleDescription="Select or create a business first to compare supplier quotations." />
    );
  }

  const { lowestUnitPriceRow, lowestLandedCostRow } = getComparisonSummaryCards(comparison);

  return (
    <div className="page-container">
      <PageHeader
        title="Quotation Comparison"
        subtitle={
          <>
            Compare confirmed supplier quotations by effective landed cost per unit for{" "}
            <strong>{activeBusiness.businessName}</strong>
          </>
        }
      />

      <section className="card section-gap" aria-label="Select product to compare">
        {productsLoading ? (
          <LoadingSpinner label="Loading products..." inline />
        ) : products.length === 0 ? (
          <EmptyState
            className="empty-state"
            title="No active products"
            description="Add products and confirmed quotations before comparing supplier prices."
            action={
              <Link to="/products" className="btn btn-primary">
                Go to Products
              </Link>
            }
          />
        ) : (
          <div className="compare-controls">
            <div className="form-field compare-select-field">
              <label htmlFor="compare-product">Select product</label>
              <select
                id="compare-product"
                value={selectedProductId}
                onChange={(e) => setSelectedProductId(e.target.value)}
                disabled={comparing}
              >
                {products.map((product) => (
                  <option key={product.id} value={product.id}>
                    {product.productName} ({product.unit})
                  </option>
                ))}
              </select>
            </div>
            <button
              type="button"
              className="btn btn-secondary"
              onClick={() => void runComparison()}
              disabled={comparing || !selectedProductId}
            >
              {comparing ? "Comparing..." : "Refresh"}
            </button>
          </div>
        )}
      </section>

      {error && (
        <div className="section-gap">
          <ErrorMessage
            title="Comparison failed"
            message={error}
            onRetry={() => void runComparison()}
          />
        </div>
      )}

      {comparing ? (
        <div className="card section-gap">
          <LoadingSpinner label="Comparing confirmed quotations..." />
        </div>
      ) : (
        comparison && (
          <section className="card section-gap" aria-label="Comparison results">
            <div className="card-header">
              <div>
                <h3>
                  {comparison.productName} ({comparison.unit})
                </h3>
                <p className="page-subheading">
                  {comparison.productCategory ? `${comparison.productCategory} · ` : ""}
                  Ranked by effective landed cost per {comparison.unit}, never raw quotation totals alone.
                </p>
              </div>
              <div className="pill-group">
                {comparison.hasDifferentQuantities && (
                  <StatusBadge status="INFO" label="Normalized by Unit" variant="info" />
                )}
                <span className="env-pill">
                  {comparison.comparisons.length}{" "}
                  {comparison.comparisons.length === 1 ? "quote" : "quotes"}
                </span>
              </div>
            </div>

            {comparison.warnings.length > 0 && (
              <div className="compare-warnings-box section-gap-sm" role="alert">
                <strong>Comparison Advisories ({comparison.warnings.length})</strong>
                <ul>
                  {comparison.warnings.map((warning, idx) => (
                    <li key={idx}>{warning}</li>
                  ))}
                </ul>
              </div>
            )}

            {comparison.comparisons.length === 0 ? (
              <EmptyState
                className="empty-state"
                title="No unit-compatible confirmed quotations to compare"
                description={`Confirm at least one quotation containing ${comparison.productName} (${comparison.unit}) to compare suppliers.`}
                action={
                  <Link to="/quotations" className="btn btn-secondary btn-sm">
                    Review Quotations
                  </Link>
                }
              />
            ) : (
              <>
                <div className="compare-highlights-grid section-gap-sm">
                  <div className="compare-highlight-card">
                    <span className="compare-highlight-label">Lowest Unit Price (Base Rate)</span>
                    {lowestUnitPriceRow ? (
                      <>
                        <strong className="compare-highlight-value tabular-nums">
                          {formatInr(lowestUnitPriceRow.unitPrice)} / {comparison.unit}
                        </strong>
                        <span className="compare-highlight-sub">
                          {lowestUnitPriceRow.supplierName} (Qty: {lowestUnitPriceRow.quotedQuantity}{" "}
                          {lowestUnitPriceRow.unit})
                        </span>
                      </>
                    ) : (
                      <>
                        <strong className="compare-highlight-value">Not Declared</strong>
                        <span className="compare-highlight-sub">
                          Specifications differ across quotations
                        </span>
                      </>
                    )}
                  </div>

                  <div
                    className={`compare-highlight-card${
                      lowestLandedCostRow ? " compare-highlight-winner" : " compare-highlight-warn"
                    }`}
                  >
                    <span className="compare-highlight-label">
                      Lowest Landed Cost (All Charges &amp; Tax)
                    </span>
                    {lowestLandedCostRow && lowestLandedCostRow.effectiveLandedUnitCost !== null ? (
                      <>
                        <strong className="compare-highlight-value tabular-nums">
                          {formatInr(lowestLandedCostRow.effectiveLandedUnitCost)} / {comparison.unit}
                        </strong>
                        <span className="compare-highlight-sub">
                          {lowestLandedCostRow.supplierName} (Final:{" "}
                          {formatInr(lowestLandedCostRow.allocatedTotalAmount)})
                        </span>
                      </>
                    ) : (
                      <>
                        <strong className="compare-highlight-value">Cannot Declare Winner</strong>
                        <span className="compare-highlight-sub">
                          Review warnings above (incomplete charges, mixed GST, or differing specs)
                        </span>
                      </>
                    )}
                  </div>
                </div>

                <div className="table-wrap">
                  <table className="data-table compare-table-wide">
                    <thead>
                      <tr>
                        <th>Supplier &amp; Quote</th>
                        <th>Qty / Unit</th>
                        <th className="col-num">Unit Price</th>
                        <th className="col-num">Subtotal</th>
                        <th className="col-num">Transport</th>
                        <th className="col-num">Loading</th>
                        <th className="col-num">Unloading</th>
                        <th className="col-num">Other Charges</th>
                        <th className="col-num">Discount</th>
                        <th className="col-num">GST</th>
                        <th className="col-num">Final Total</th>
                        <th className="col-num">Landed Cost / {comparison.unit}</th>
                        <th>Delivery</th>
                        <th>Comparison Badges</th>
                      </tr>
                    </thead>
                    <tbody>
                      {comparison.comparisons.map((item) => {
                        const isLowestLanded =
                          comparison.fairComparisonAvailable &&
                          item.totalAmountComplete &&
                          item.quotationId === comparison.lowestLandedCostQuotationId;
                        const isLowestUnitPrice =
                          item.quotationId === comparison.lowestUnitPriceQuotationId;

                        return (
                          <tr
                            key={item.quotationId}
                            className={isLowestLanded ? "compare-row-best" : undefined}
                          >
                            <td>
                              <div className="dash-cell-strong">{item.supplierName}</div>
                              <div className="compare-date">
                                <Link
                                  to={`/quotations?quotationId=${encodeURIComponent(item.quotationId)}`}
                                  className="dash-row-link"
                                >
                                  {item.quotationNumber || "View quote"}
                                </Link>{" "}
                                · {formatShortDate(item.quotationDate)}
                              </div>
                              {item.specification && (
                                <div className="compare-spec-note">{item.specification}</div>
                              )}
                              {item.multiItemQuotation && (
                                <div className="compare-spec-note">
                                  Allocated from {item.quotationItemCount}-item quote
                                </div>
                              )}
                            </td>
                            <td className="dash-cell-nowrap">
                              {item.quotedQuantity} {item.unit}
                            </td>
                            <td className="col-num">
                              <strong>{formatInr(item.unitPrice)}</strong>
                            </td>
                            <td className="col-num">{formatInr(item.subtotal)}</td>
                            <td className="col-num">
                              {formatOptionalCharge(item.transportCharge, "Unknown")}
                            </td>
                            <td className="col-num">
                              {formatOptionalCharge(item.loadingCharge, "—")}
                            </td>
                            <td className="col-num">
                              {formatOptionalCharge(item.unloadingCharge, "—")}
                            </td>
                            <td className="col-num">
                              {formatOptionalCharge(item.otherCharges, "Unknown")}
                            </td>
                            <td className="col-num">
                              {item.discountAmount !== null &&
                              Number(item.discountAmount) > 0 ? (
                                <span className="compare-discount">
                                  -{formatInr(item.discountAmount)}
                                </span>
                              ) : (
                                "—"
                              )}
                            </td>
                            <td className="col-num">{renderGstCell(item)}</td>
                            <td className="col-num">
                              {item.totalAmountComplete && item.allocatedTotalAmount !== null ? (
                                <div>
                                  <strong>{formatInr(item.allocatedTotalAmount)}</strong>
                                  {item.multiItemQuotation && item.totalAmount !== null && (
                                    <div className="compare-date">
                                      Full quote: {formatInr(item.totalAmount)}
                                    </div>
                                  )}
                                </div>
                              ) : (
                                <span className="incomplete-tag">Incomplete</span>
                              )}
                            </td>
                            <td className="col-num">
                              {item.totalAmountComplete &&
                              item.effectiveLandedUnitCost !== null ? (
                                <strong className="compare-landed-val">
                                  {formatInr(item.effectiveLandedUnitCost)}
                                </strong>
                              ) : (
                                <span className="incomplete-tag">Incomplete</span>
                              )}
                            </td>
                            <td className="dash-cell-nowrap">
                              {item.expectedDeliveryDate
                                ? formatShortDate(item.expectedDeliveryDate)
                                : "—"}
                            </td>
                            <td>
                              <div className="compare-badge-stack">
                                {isLowestLanded && (
                                  <StatusBadge
                                    status="ACTIVE"
                                    label="Lowest Landed Cost"
                                    variant="success"
                                  />
                                )}
                                {isLowestUnitPrice && (
                                  <StatusBadge
                                    status="INFO"
                                    label="Lowest Unit Price"
                                    variant="info"
                                  />
                                )}
                                {!isLowestLanded && item.totalAmountComplete && (
                                  <StatusBadge
                                    status="COMPLETE"
                                    label="Complete"
                                    variant="neutral"
                                  />
                                )}
                                {!item.totalAmountComplete && (
                                  <StatusBadge
                                    status="INCOMPLETE"
                                    label="Incomplete Charges"
                                    variant="warning"
                                  />
                                )}
                              </div>
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>

                {comparison.allocationMethodology && (
                  <p className="hint compare-methodology-note">
                    <strong>Landed Cost Formula:</strong> {comparison.allocationMethodology}
                  </p>
                )}
              </>
            )}
          </section>
        )
      )}
    </div>
  );
}
