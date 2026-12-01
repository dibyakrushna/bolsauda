import { useCallback, useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { parseApiError } from "../api/authApi";
import { compareProductApi } from "../api/comparisonApi";
import { listProductsApi } from "../api/productApi";
import { ErrorMessage } from "../components/ErrorMessage";
import { LoadingSpinner } from "../components/LoadingSpinner";
import { useBusiness } from "../context/BusinessContext";
import type { QuotationComparisonResponse } from "../types/comparison";
import type { Product } from "../types/product";
import { formatInr } from "../utils/formatters";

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
      <div className="page-container">
        <div className="card empty-state">
          <h3>No active business selected</h3>
          <p>Select or create a business first to compare supplier quotations.</p>
          <Link to="/businesses" className="btn btn-primary" style={{ textDecoration: "none" }}>
            Go to Businesses
          </Link>
        </div>
      </div>
    );
  }

  // The backend ranks complete totals ascending before incomplete totals.
  // Never mark an incomplete quotation as the lowest/cheapest.
  const lowestCompleteQuotationId =
    comparison?.comparisons.find(
      (item) => item.totalAmountComplete && item.totalAmount !== null,
    )?.quotationId ?? null;

  return (
    <div className="page-container">
      <div className="page-header-row">
        <div>
          <h2 className="page-heading">Quotation Comparison</h2>
          <p className="page-subheading">
            Compare confirmed supplier quotations for <strong>{activeBusiness.businessName}</strong>
          </p>
        </div>
      </div>

      <section className="card section-gap" aria-label="Select product to compare">
        {productsLoading ? (
          <LoadingSpinner label="Loading products..." inline />
        ) : products.length === 0 ? (
          <div className="empty-state">
            <h3>No active products</h3>
            <p>Add products and confirmed quotations before comparing supplier prices.</p>
            <Link to="/products" className="btn btn-primary" style={{ textDecoration: "none" }}>
              Go to Products
            </Link>
          </div>
        ) : (
          <div className="compare-controls">
            <div className="form-field" style={{ flex: 1, minWidth: "240px" }}>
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
                  Only confirmed quotations matching unit {comparison.unit} are shown.
                </p>
              </div>
              <span className="env-pill">
                {comparison.comparisons.length}{" "}
                {comparison.comparisons.length === 1 ? "quote" : "quotes"}
              </span>
            </div>

            {comparison.comparisons.length === 0 ? (
              <div className="empty-state">
                <h3>No confirmed quotations to compare</h3>
                <p>
                  Confirm at least one quotation containing {comparison.productName} (
                  {comparison.unit}) to compare suppliers.
                </p>
              </div>
            ) : (
              <div className="table-wrap">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>Supplier</th>
                      <th>Qty</th>
                      <th>Unit Price</th>
                      <th>Subtotal</th>
                      <th>Transport</th>
                      <th>Other Charges</th>
                      <th>Total Amount</th>
                      <th>Expected Delivery</th>
                      <th>Status</th>
                    </tr>
                  </thead>
                  <tbody>
                    {comparison.comparisons.map((item) => {
                      const isLowestComplete =
                        item.totalAmountComplete &&
                        item.quotationId === lowestCompleteQuotationId;
                      return (
                        <tr
                          key={item.quotationId}
                          className={isLowestComplete ? "compare-row-best" : undefined}
                        >
                          <td>
                            <strong>{item.supplierName}</strong>
                            <div className="compare-date">Quoted {item.quotationDate}</div>
                          </td>
                          <td>
                            {item.quotedQuantity} {item.unit}
                          </td>
                          <td>{formatInr(item.unitPrice)}</td>
                          <td>{formatInr(item.subtotal)}</td>
                          <td>{formatInr(item.transportCharge, "Unknown")}</td>
                          <td>{formatInr(item.otherCharges, "Unknown")}</td>
                          <td>
                            {item.totalAmountComplete && item.totalAmount !== null ? (
                              <strong>{formatInr(item.totalAmount)}</strong>
                            ) : (
                              <span className="incomplete-tag">Incomplete</span>
                            )}
                          </td>
                          <td>{item.expectedDeliveryDate || "—"}</td>
                          <td>
                            {isLowestComplete ? (
                              <span className="badge badge-up">Lowest Complete</span>
                            ) : item.totalAmountComplete ? (
                              <span className="badge badge-loading">Complete</span>
                            ) : (
                              <span className="badge badge-down">Incomplete Total</span>
                            )}
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
            )}
          </section>
        )
      )}
    </div>
  );
}
