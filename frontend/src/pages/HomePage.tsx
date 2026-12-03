import { useCallback, useEffect, useState, type ReactNode } from "react";
import { Link } from "react-router-dom";
import { parseApiError } from "../api/authApi";
import { fetchSystemHealth, type SystemHealthSummary } from "../api/healthApi";
import { listProductsApi } from "../api/productApi";
import { listPurchasesApi } from "../api/purchaseApi";
import { listQuotationsApi } from "../api/quotationApi";
import { listSuppliersApi } from "../api/supplierApi";
import { ErrorMessage } from "../components/ErrorMessage";
import { LoadingSpinner } from "../components/LoadingSpinner";
import { StatusBadge } from "../components/StatusBadge";
import { useAuth } from "../context/AuthContext";
import { useBusiness } from "../context/BusinessContext";
import type { Product } from "../types/product";
import type { Purchase, PurchaseStatus } from "../types/purchase";
import type { Quotation, QuotationStatus } from "../types/quotation";
import type { Supplier } from "../types/supplier";
import {
  computeAttentionRequired,
  computeDashboardMetrics,
  computeMonthlyAnalytics,
  filterQuotations,
  formatDashboardDate,
  formatShortDate,
  getGreeting,
  getRecentPurchases,
  type QuotationStatusFilter,
} from "../utils/dashboardMetrics";
import { formatInr, formatInrWhole } from "../utils/formatters";

interface DashboardDataset {
  quotations: Quotation[];
  suppliers: Supplier[];
  products: Product[];
  purchases: Purchase[];
}

const EMPTY_DATA: DashboardDataset = {
  quotations: [],
  suppliers: [],
  products: [],
  purchases: [],
};

function quotationBadgeClass(status: QuotationStatus): string {
  if (status === "CONFIRMED") return "badge badge-up badge-success";
  if (status === "REJECTED" || status === "EXPIRED") return "badge badge-down badge-danger";
  return "badge badge-loading badge-warning";
}

function purchaseBadgeClass(status: PurchaseStatus): string {
  if (status === "DELIVERED") return "badge badge-up badge-success";
  if (status === "CANCELLED") return "badge badge-down badge-danger";
  return "badge badge-loading badge-warning";
}

function formatPurchaseStatusLabel(status: PurchaseStatus): string {
  return status.replace(/_/g, " ");
}

function formatQuotationTotal(quotation: Quotation): {
  label: string;
  subtotalHint: string | null;
  isComplete: boolean;
} {
  if (quotation.totalAmountComplete && quotation.totalAmount !== null) {
    return {
      label: formatInr(quotation.totalAmount),
      subtotalHint: null,
      isComplete: true,
    };
  }
  const hasSubtotal =
    quotation.subtotal !== null &&
    quotation.subtotal !== undefined &&
    Number.isFinite(Number(quotation.subtotal));
  return {
    label: "Incomplete charges",
    subtotalHint: hasSubtotal ? `Items: ${formatInr(quotation.subtotal)}` : null,
    isComplete: false,
  };
}

function formatPurchaseDelivery(purchase: Purchase): string {
  if (purchase.actualDeliveryDate) {
    return `Delivered ${formatShortDate(purchase.actualDeliveryDate)}`;
  }
  if (purchase.expectedDeliveryDate) {
    return `Due ${formatShortDate(purchase.expectedDeliveryDate)}`;
  }
  return "Date not set";
}

interface KpiCardProps {
  label: string;
  value: string | number;
  hint: string;
  meta: string;
  to: string;
  icon: ReactNode;
}

function KpiCard({ label, value, hint, meta, to, icon }: KpiCardProps) {
  return (
    <Link to={to} className="dash-kpi-card">
      <div className="dash-kpi-top">
        <span className="dash-kpi-label">{label}</span>
        <span className="dash-kpi-icon" aria-hidden="true">
          {icon}
        </span>
      </div>
      <div className="dash-kpi-value tabular-nums">{value}</div>
      <div className="dash-kpi-hint">{hint}</div>
      <div className="dash-kpi-meta">
        <span>{meta}</span>
        <span className="dash-kpi-arrow" aria-hidden="true">
          →
        </span>
      </div>
    </Link>
  );
}

interface QuickActionProps {
  title: string;
  subtitle: string;
  to: string;
  primary?: boolean;
  icon: ReactNode;
}

function QuickActionTile({ title, subtitle, to, primary = false, icon }: QuickActionProps) {
  return (
    <Link to={to} className={`dash-action-tile${primary ? " dash-action-tile-primary" : ""}`}>
      <span className="dash-action-icon" aria-hidden="true">
        {icon}
      </span>
      <span className="dash-action-text">
        <span className="dash-action-title">{title}</span>
        <span className="dash-action-subtitle">{subtitle}</span>
      </span>
    </Link>
  );
}

export function HomePage() {
  const { user } = useAuth();
  const {
    businesses,
    activeBusiness,
    loading: businessLoading,
    selectBusiness,
  } = useBusiness();
  const businessId = activeBusiness?.id;

  const [dataset, setDataset] = useState<DashboardDataset>(EMPTY_DATA);
  const [dataLoading, setDataLoading] = useState(false);
  const [dataError, setDataError] = useState<string | null>(null);
  const [quoteSearch, setQuoteSearch] = useState("");
  const [quoteStatusFilter, setQuoteStatusFilter] = useState<QuotationStatusFilter>("ALL");

  const [systemHealth, setSystemHealth] = useState<SystemHealthSummary | null>(null);
  const [healthLoading, setHealthLoading] = useState(true);

  const loadDashboardData = useCallback(async (targetBusinessId: string) => {
    setDataLoading(true);
    setDataError(null);
    try {
      const [quotations, suppliers, products, purchases] = await Promise.all([
        listQuotationsApi(targetBusinessId),
        listSuppliersApi(targetBusinessId),
        listProductsApi(targetBusinessId),
        listPurchasesApi(targetBusinessId),
      ]);
      setDataset({ quotations, suppliers, products, purchases });
    } catch (err) {
      setDataError(parseApiError(err, "Unable to load business metrics right now.").message);
    } finally {
      setDataLoading(false);
    }
  }, []);

  const checkHealth = useCallback(async () => {
    setHealthLoading(true);
    const summary = await fetchSystemHealth();
    setSystemHealth(summary);
    setHealthLoading(false);
  }, []);

  useEffect(() => {
    setQuoteSearch("");
    setQuoteStatusFilter("ALL");
    if (!businessId) {
      setDataset(EMPTY_DATA);
      setDataError(null);
      return;
    }
    void loadDashboardData(businessId);
  }, [businessId, loadDashboardData]);

  useEffect(() => {
    void checkHealth();
  }, [checkHealth]);

  const metrics = computeDashboardMetrics(dataset);
  const monthlyAnalytics = computeMonthlyAnalytics({
    quotations: dataset.quotations,
    purchases: dataset.purchases,
  });
  const attention = computeAttentionRequired({
    quotations: dataset.quotations,
    purchases: dataset.purchases,
  });
  const recentQuotationResult = filterQuotations(
    dataset.quotations,
    { query: quoteSearch, status: quoteStatusFilter },
    5,
  );
  const recentQuotations = recentQuotationResult.matches;
  const hasQuoteFilter = quoteSearch.trim().length > 0 || quoteStatusFilter !== "ALL";
  const recentPurchases = getRecentPurchases(dataset.purchases, 5);
  const todayLabel = formatDashboardDate();
  const greeting = getGreeting(user?.fullName);

  const totalPurchaseValueLabel =
    metrics.totalPurchaseValue !== null
      ? formatInr(metrics.totalPurchaseValue)
      : "No recorded purchases";

  const maxMonthlyPurchase = Math.max(
    ...monthlyAnalytics.points.map((point) => point.purchaseValue),
    0,
  );
  const maxMonthlyQuotations = Math.max(
    ...monthlyAnalytics.points.map((point) => point.quotationCount),
    0,
  );

  const attentionTotalAlerts =
    attention.draftQuotations.length +
    attention.pendingDeliveries.length +
    attention.incompleteQuotations.length;

  const quickActions: QuickActionProps[] = [
    {
      title: "Create quotation using voice",
      subtitle: "Speak Hinglish, Hindi, Odia or English",
      to: "/quotations/voice",
      primary: true,
      icon: (
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
          <path d="M12 1a3 3 0 0 0-3 3v8a3 3 0 0 0 6 0V4a3 3 0 0 0-3-3z" />
          <path d="M19 10v2a7 7 0 0 1-14 0v-2" />
          <line x1="12" y1="19" x2="12" y2="23" />
          <line x1="8" y1="23" x2="16" y2="23" />
        </svg>
      ),
    },
    {
      title: "Enter quotation manually",
      subtitle: "Create draft quote from supplier sheet",
      to: "/quotations",
      icon: (
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
          <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z" />
          <polyline points="14 2 14 8 20 8" />
          <line x1="16" y1="13" x2="8" y2="13" />
          <line x1="16" y1="17" x2="8" y2="17" />
        </svg>
      ),
    },
    {
      title: "Upload quotation audio",
      subtitle: "Extract quote from WAV, MP3 or M4A call",
      to: "/quotations/voice?mode=upload",
      icon: (
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
          <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4" />
          <polyline points="17 8 12 3 7 8" />
          <line x1="12" y1="3" x2="12" y2="15" />
        </svg>
      ),
    },
    {
      title: "Compare supplier quotations",
      subtitle: "Compare item rates side-by-side",
      to: "/comparisons",
      icon: (
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
          <line x1="18" y1="20" x2="18" y2="10" />
          <line x1="12" y1="20" x2="12" y2="4" />
          <line x1="6" y1="20" x2="6" y2="14" />
        </svg>
      ),
    },
    {
      title: "Add supplier",
      subtitle: "Register dealer or wholesaler contact",
      to: "/suppliers",
      icon: (
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
          <path d="M16 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2" />
          <circle cx="8.5" cy="7" r="4" />
          <line x1="20" y1="8" x2="20" y2="14" />
          <line x1="23" y1="11" x2="17" y2="11" />
        </svg>
      ),
    },
    {
      title: "Add product",
      subtitle: "Add cement, steel, sand or fittings SKUs",
      to: "/products",
      icon: (
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
          <path d="M21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16z" />
          <polyline points="3.27 6.96 12 12.01 20.73 6.96" />
          <line x1="12" y1="22.08" x2="12" y2="12" />
        </svg>
      ),
    },
  ];

  const quotationMeta =
    metrics.totalQuotations === 0
      ? "No quotations recorded yet"
      : metrics.incompleteQuotations > 0
        ? `${metrics.incompleteQuotations} missing details or charges`
        : "All quotations have complete charges";

  const supplierMeta =
    metrics.totalSuppliers === 0
      ? "Add your first supplier"
      : metrics.inactiveSuppliers > 0
        ? `${metrics.inactiveSuppliers} inactive supplier${metrics.inactiveSuppliers > 1 ? "s" : ""}`
        : "100% of suppliers active";

  const purchaseMeta =
    metrics.totalPurchases === 0
      ? "Convert a confirmed quote to purchase"
      : `${metrics.pendingDeliveries} pending · ${metrics.deliveredPurchases} delivered`;

  const productMeta =
    metrics.totalProducts === 0
      ? "Build your material catalog"
      : metrics.distinctProductCategories > 0
        ? `${metrics.distinctProductCategories} categor${metrics.distinctProductCategories === 1 ? "y" : "ies"} · ${metrics.inactiveProducts} inactive`
        : `${metrics.inactiveProducts} inactive`;

  return (
    <div className="page-container dash-root">
      {/* 1. Dashboard Header */}
      <section className="dash-header-card">
        <div className="dash-header-main">
          <div className="dash-header-meta">
            <span className="dash-date-pill">{todayLabel}</span>
            {activeBusiness && (
              <span className="dash-business-badge">
                Active Business: <strong>{activeBusiness.businessName}</strong>
              </span>
            )}
          </div>
          <h2 className="dash-greeting">{greeting}</h2>
          <p className="dash-subtitle">
            {activeBusiness
              ? `Procurement intelligence for ${activeBusiness.businessName}${
                  activeBusiness.businessType ? ` (${activeBusiness.businessType})` : ""
                }.`
              : "Select or create a business workspace to track quotations, suppliers, and purchases."}
          </p>
        </div>

        <div className="dash-header-controls">
          {businesses.length > 1 && (
            <label className="dash-business-switch">
              <span>Workspace</span>
              <select
                value={activeBusiness?.id ?? ""}
                onChange={(e) => selectBusiness(e.target.value)}
                aria-label="Select active business"
              >
                {businesses.map((biz) => (
                  <option key={biz.id} value={biz.id}>
                    {biz.businessName}
                  </option>
                ))}
              </select>
            </label>
          )}
          {businessId && (
            <button
              type="button"
              className="btn btn-secondary"
              disabled={dataLoading}
              onClick={() => void loadDashboardData(businessId)}
            >
              {dataLoading ? "Refreshing..." : "Refresh Data"}
            </button>
          )}
        </div>
      </section>

      {businessLoading && !activeBusiness ? (
        <div className="card">
          <LoadingSpinner label="Loading business workspace..." />
        </div>
      ) : !activeBusiness ? (
        <section className="card dash-onboarding-card">
          <div>
            <h3>No Active Business Selected</h3>
            <p className="copy">
              Create your hardware or construction-material business profile to manage suppliers,
              products, quotations, and purchases—or jump straight into voice extraction.
            </p>
          </div>
          <div className="dash-onboarding-actions">
            <Link to="/businesses" className="btn btn-primary">
              Set Up Business
            </Link>
            <Link to="/quotations/voice" className="btn btn-secondary">
              Try Voice Quotation
            </Link>
          </div>
        </section>
      ) : (
        <>
          {dataError && (
            <ErrorMessage
              title="Dashboard Data Error"
              message={dataError}
              onRetry={() => void loadDashboardData(activeBusiness.id)}
            />
          )}

          {/* 2. Business KPI Cards */}
          <section aria-label="Business KPIs" className="dash-section">
            <div className="dash-section-heading">
              <h3>Business Overview</h3>
              {dataLoading && <span className="dash-sync-note">Updating live records...</span>}
            </div>

            {dataLoading && dataset.quotations.length === 0 && dataset.purchases.length === 0 ? (
              <div className="card">
                <LoadingSpinner label="Loading procurement KPIs..." />
              </div>
            ) : (
              <>
                <div className="dash-kpi-grid">
                  <KpiCard
                    label="Total Quotations"
                    value={metrics.totalQuotations}
                    hint={`${metrics.confirmedQuotations} confirmed · ${metrics.pendingQuotations} draft`}
                    meta={quotationMeta}
                    to="/quotations"
                    icon={
                      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                        <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z" />
                        <polyline points="14 2 14 8 20 8" />
                      </svg>
                    }
                  />
                  <KpiCard
                    label="Active Suppliers"
                    value={metrics.activeSuppliers}
                    hint={`${metrics.totalSuppliers} total registered dealers`}
                    meta={supplierMeta}
                    to="/suppliers"
                    icon={
                      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                        <path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2" />
                        <circle cx="9" cy="7" r="4" />
                        <path d="M23 21v-2a4 4 0 0 0-3-3.87" />
                        <path d="M16 3.13a4 4 0 0 1 0 7.75" />
                      </svg>
                    }
                  />
                  <KpiCard
                    label="Total Purchases"
                    value={metrics.totalPurchases}
                    hint={`Spend: ${totalPurchaseValueLabel}`}
                    meta={purchaseMeta}
                    to="/purchases"
                    icon={
                      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                        <circle cx="9" cy="21" r="1" />
                        <circle cx="20" cy="21" r="1" />
                        <path d="M1 1h4l2.68 13.39a2 2 0 0 0 2 1.61h9.72a2 2 0 0 0 2-1.61L23 6H6" />
                      </svg>
                    }
                  />
                  <KpiCard
                    label="Total Products"
                    value={metrics.totalProducts}
                    hint={`${metrics.activeProducts} active catalog SKUs`}
                    meta={productMeta}
                    to="/products"
                    icon={
                      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                        <path d="M21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16z" />
                      </svg>
                    }
                  />
                </div>

                <div className="dash-secondary-kpis">
                  <Link to="/quotations" className="dash-mini-stat">
                    <span className="dash-mini-label">Pending Quotations (Draft)</span>
                    <strong className="dash-mini-value tabular-nums">
                      {metrics.pendingQuotations}
                    </strong>
                  </Link>
                  <Link to="/purchases" className="dash-mini-stat">
                    <span className="dash-mini-label">Pending Deliveries</span>
                    <strong className="dash-mini-value tabular-nums">
                      {metrics.pendingDeliveries}
                    </strong>
                  </Link>
                  <Link to="/purchases" className="dash-mini-stat dash-mini-stat-accent">
                    <span className="dash-mini-label">Total Purchase Value (Active Orders)</span>
                    <strong className="dash-mini-value tabular-nums">
                      {totalPurchaseValueLabel}
                    </strong>
                  </Link>
                </div>
              </>
            )}
          </section>

          {/* 3. Attention Required */}
          <section aria-label="Attention Required" className="dash-section">
            <div className="dash-section-heading">
              <div className="dash-heading-with-badge">
                <h3>Attention Required</h3>
                <span
                  className={
                    attentionTotalAlerts > 0 ? "badge badge-loading" : "badge badge-up"
                  }
                >
                  {attentionTotalAlerts > 0 ? `${attentionTotalAlerts} open items` : "All clear"}
                </span>
              </div>
              <span className="dash-section-caption">
                Action items derived directly from live quotations and purchases
              </span>
            </div>

            <div className="dash-attention-grid">
              {/* Draft Quotations */}
              <div className="card dash-attention-card">
                <div className="dash-attention-header">
                  <div>
                    <h4>Draft Quotations</h4>
                    <p>Awaiting review & confirmation</p>
                  </div>
                  <span
                    className={`dash-attention-count tabular-nums${
                      attention.draftQuotations.length > 0 ? " dash-count-warn" : ""
                    }`}
                  >
                    {attention.draftQuotations.length}
                  </span>
                </div>

                {attention.draftQuotations.length === 0 ? (
                  <p className="dash-attention-ok">No draft quotations waiting confirmation.</p>
                ) : (
                  <ul className="dash-attention-list">
                    {attention.draftQuotations.slice(0, 3).map((quotation) => (
                      <li key={quotation.id}>
                        <Link
                          to={`/quotations?quotationId=${encodeURIComponent(quotation.id)}`}
                          className="dash-attention-row-link"
                        >
                          <span className="dash-attention-link">
                            <span className="dash-attention-item-title">
                              {quotation.supplierName}
                            </span>
                            <span className="dash-attention-item-sub">
                              {quotation.quotationNumber || "Unnumbered"} ·{" "}
                              {formatShortDate(quotation.quotationDate)}
                            </span>
                          </span>
                          <span className="dash-attention-tag tabular-nums">
                            {quotation.totalAmountComplete && quotation.totalAmount !== null
                              ? formatInr(quotation.totalAmount)
                              : "Incomplete"}
                          </span>
                        </Link>
                      </li>
                    ))}
                  </ul>
                )}

                <div className="dash-attention-footer">
                  <Link to="/quotations" className="dash-row-link">
                    Review quotations →
                  </Link>
                </div>
              </div>

              {/* Pending Deliveries */}
              <div className="card dash-attention-card">
                <div className="dash-attention-header">
                  <div>
                    <h4>Pending Deliveries</h4>
                    <p>
                      {attention.overdueDeliveriesCount > 0
                        ? `${attention.overdueDeliveriesCount} past expected delivery date`
                        : "Open purchase orders in progress"}
                    </p>
                  </div>
                  <span
                    className={`dash-attention-count tabular-nums${
                      attention.overdueDeliveriesCount > 0
                        ? " dash-count-danger"
                        : attention.pendingDeliveries.length > 0
                          ? " dash-count-warn"
                          : ""
                    }`}
                  >
                    {attention.pendingDeliveries.length}
                  </span>
                </div>

                {attention.pendingDeliveries.length === 0 ? (
                  <p className="dash-attention-ok">No pending purchase deliveries.</p>
                ) : (
                  <ul className="dash-attention-list">
                    {attention.pendingDeliveries.slice(0, 3).map(({ purchase, isOverdue }) => (
                      <li key={purchase.id}>
                        <Link
                          to={`/purchases?purchaseId=${encodeURIComponent(purchase.id)}`}
                          className="dash-attention-row-link"
                        >
                          <span className="dash-attention-link">
                            <span className="dash-attention-item-title">
                              {purchase.supplierName}
                            </span>
                            <span className="dash-attention-item-sub">
                              {purchase.purchaseNumber || "Order"} ·{" "}
                              {purchase.expectedDeliveryDate
                                ? `${isOverdue ? "Overdue since" : "Due"} ${formatShortDate(purchase.expectedDeliveryDate)}`
                                : "No delivery date"}
                            </span>
                          </span>
                          <span
                            className={isOverdue ? "badge badge-down" : "badge badge-loading"}
                          >
                            {isOverdue ? "Overdue" : formatPurchaseStatusLabel(purchase.status)}
                          </span>
                        </Link>
                      </li>
                    ))}
                  </ul>
                )}

                <div className="dash-attention-footer">
                  <Link to="/purchases" className="dash-row-link">
                    Track deliveries →
                  </Link>
                </div>
              </div>

              {/* Incomplete Quotations */}
              <div className="card dash-attention-card">
                <div className="dash-attention-header">
                  <div>
                    <h4>Incomplete Quotations</h4>
                    <p>Missing charges, numbers or dates</p>
                  </div>
                  <span
                    className={`dash-attention-count tabular-nums${
                      attention.incompleteQuotations.length > 0 ? " dash-count-warn" : ""
                    }`}
                  >
                    {attention.incompleteQuotations.length}
                  </span>
                </div>

                {attention.incompleteQuotations.length === 0 ? (
                  <p className="dash-attention-ok">All quotation records have complete details.</p>
                ) : (
                  <ul className="dash-attention-list">
                    {attention.incompleteQuotations
                      .slice(0, 3)
                      .map(({ quotation, missingFields }) => (
                        <li key={quotation.id}>
                          <Link
                            to={`/quotations?quotationId=${encodeURIComponent(quotation.id)}`}
                            className="dash-attention-row-link"
                          >
                            <span className="dash-attention-link">
                              <span className="dash-attention-item-title">
                                {quotation.supplierName}
                              </span>
                              <span className="dash-attention-item-sub">
                                Missing: {missingFields.join(", ")}
                              </span>
                            </span>
                            <span className={quotationBadgeClass(quotation.status)}>
                              {quotation.status}
                            </span>
                          </Link>
                        </li>
                      ))}
                  </ul>
                )}

                <div className="dash-attention-footer">
                  <Link to="/quotations" className="dash-row-link">
                    Complete quotation details →
                  </Link>
                </div>
              </div>
            </div>
          </section>

          {/* 4. Monthly Procurement Analytics */}
          <section aria-label="Monthly Procurement Analytics" className="dash-section">
            <div className="card dash-analytics-card">
              <div className="dash-analytics-header">
                <div>
                  <h3>Monthly Procurement Analytics</h3>
                  <p className="dash-panel-subtitle">
                    Monthly non-cancelled purchase spend and quotation volume from recorded dates
                  </p>
                </div>
                {monthlyAnalytics.points.length > 0 && (
                  <div className="dash-analytics-legend">
                    <span className="dash-legend-item">
                      <span className="dash-legend-dot dash-legend-purchase" />
                      Purchase Value (INR)
                    </span>
                    <span className="dash-legend-item">
                      <span className="dash-legend-dot dash-legend-quote" />
                      Quotations Received
                    </span>
                  </div>
                )}
              </div>

              {monthlyAnalytics.points.length === 0 ? (
                <div className="dash-empty-box">
                  <p>
                    No historical monthly quotation or purchase activity recorded yet for{" "}
                    {activeBusiness.businessName}. Record quotations or purchase orders to view
                    monthly procurement trends.
                  </p>
                  <div className="dash-empty-actions">
                    <Link to="/quotations/voice" className="btn btn-primary btn-sm">
                      Create Voice Quotation
                    </Link>
                    <Link to="/purchases" className="btn btn-secondary btn-sm">
                      Record Purchase
                    </Link>
                  </div>
                </div>
              ) : (
                <>
                  <div className="dash-analytics-summary">
                    <div className="dash-analytics-stat">
                      <span>Tracked Months</span>
                      <strong className="tabular-nums">{monthlyAnalytics.points.length}</strong>
                    </div>
                    <div className="dash-analytics-stat">
                      <span>Period Purchase Value</span>
                      <strong className="tabular-nums">
                        {monthlyAnalytics.totalPurchases > 0
                          ? formatInr(monthlyAnalytics.totalPurchaseValue)
                          : "No purchases yet"}
                      </strong>
                    </div>
                    <div className="dash-analytics-stat">
                      <span>Period Quotations</span>
                      <strong className="tabular-nums">
                        {monthlyAnalytics.totalQuotations} quotes ({monthlyAnalytics.totalPurchases}{" "}
                        orders)
                      </strong>
                    </div>
                  </div>

                  {monthlyAnalytics.totalPurchases === 0 && (
                    <div className="dash-analytics-callout" role="note">
                      <span>
                        Purchase spending will appear here after a confirmed quotation is converted
                        into a purchase. Showing recorded monthly quotation activity below.
                      </span>
                      <div className="dash-analytics-callout-links">
                        <Link to="/quotations" className="dash-row-link">
                          Review quotations →
                        </Link>
                        <Link to="/purchases" className="dash-row-link">
                          Create purchase →
                        </Link>
                      </div>
                    </div>
                  )}

                  <div className="dash-chart-frame" role="region" aria-label="Monthly comparison chart">
                    <div className="dash-chart-grid">
                      {monthlyAnalytics.points.map((point) => {
                        const purchaseHeightPct =
                          maxMonthlyPurchase > 0 && point.purchaseValue > 0
                            ? Math.max(8, Math.round((point.purchaseValue / maxMonthlyPurchase) * 100))
                            : 0;
                        const quoteHeightPct =
                          maxMonthlyQuotations > 0 && point.quotationCount > 0
                            ? Math.max(10, Math.round((point.quotationCount / maxMonthlyQuotations) * 100))
                            : 0;

                        return (
                          <div key={point.monthKey} className="dash-chart-col">
                            <div className="dash-chart-bars">
                              <div className="dash-bar-slot">
                                <span className="dash-bar-val tabular-nums">
                                  {formatInrWhole(point.purchaseValue)}
                                </span>
                                <div className="dash-bar-track">
                                  <div
                                    className="dash-bar-fill dash-bar-purchase"
                                    style={{ height: `${purchaseHeightPct}%` }}
                                    title={`${point.label}: ${formatInr(point.purchaseValue)} across ${point.purchaseCount} purchases`}
                                  />
                                </div>
                              </div>
                              <div className="dash-bar-slot">
                                <span className="dash-bar-val tabular-nums">
                                  {point.quotationCount}q
                                </span>
                                <div className="dash-bar-track">
                                  <div
                                    className="dash-bar-fill dash-bar-quote"
                                    style={{ height: `${quoteHeightPct}%` }}
                                    title={`${point.label}: ${point.quotationCount} quotations`}
                                  />
                                </div>
                              </div>
                            </div>
                            <div className="dash-chart-label">{point.label}</div>
                            <div className="dash-chart-sub tabular-nums">
                              {point.purchaseCount > 0
                                ? formatInr(point.purchaseValue)
                                : "No purchases"}{" "}
                              · {point.quotationCount}{" "}
                              {point.quotationCount === 1 ? "quote" : "quotes"}
                            </div>
                          </div>
                        );
                      })}
                    </div>
                  </div>
                </>
              )}
            </div>
          </section>

          {/* 5. Quick Actions */}
          <section aria-label="Quick Actions" className="dash-section">
            <div className="dash-section-heading">
              <h3>Quick Actions</h3>
              <span className="dash-section-caption">Start daily procurement workflows</span>
            </div>
            <div className="dash-actions-grid">
              {quickActions.map((action) => (
                <QuickActionTile key={action.title} {...action} />
              ))}
            </div>
          </section>

          {/* 6. Recent Quotations + Purchase Overview */}
          <div className="dash-panels-grid">
            {/* Recent Quotations */}
            <section className="card dash-panel-card" aria-label="Recent Quotations">
              <div className="card-header">
                <div>
                  <h3>Recent Quotations</h3>
                  <p className="dash-panel-subtitle">
                    {hasQuoteFilter
                      ? `Showing ${recentQuotations.length} of ${recentQuotationResult.totalMatches} matching quotes`
                      : `Latest ${recentQuotations.length} of ${metrics.totalQuotations} supplier quotes`}
                  </p>
                </div>
                <Link to="/quotations" className="btn btn-secondary btn-sm">
                  View All
                </Link>
              </div>

              {dataset.quotations.length > 0 && (
                <div className="dash-filter-bar">
                  <input
                    type="search"
                    value={quoteSearch}
                    onChange={(e) => setQuoteSearch(e.target.value)}
                    placeholder="Search supplier, quote # or item..."
                    aria-label="Search recent quotations"
                  />
                  <select
                    value={quoteStatusFilter}
                    onChange={(e) =>
                      setQuoteStatusFilter(e.target.value as QuotationStatusFilter)
                    }
                    aria-label="Filter quotations by status"
                  >
                    <option value="ALL">All Statuses</option>
                    <option value="DRAFT">Draft</option>
                    <option value="CONFIRMED">Confirmed</option>
                    <option value="REJECTED">Rejected</option>
                    <option value="EXPIRED">Expired</option>
                  </select>
                  {hasQuoteFilter && (
                    <button
                      type="button"
                      className="btn btn-secondary btn-sm"
                      onClick={() => {
                        setQuoteSearch("");
                        setQuoteStatusFilter("ALL");
                      }}
                    >
                      Clear
                    </button>
                  )}
                </div>
              )}

              {dataset.quotations.length === 0 ? (
                <div className="dash-empty-box">
                  <p>No quotations recorded for {activeBusiness.businessName} yet.</p>
                  <div className="dash-empty-actions">
                    <Link to="/quotations/voice" className="btn btn-primary btn-sm">
                      Voice Quotation
                    </Link>
                    <Link to="/quotations" className="btn btn-secondary btn-sm">
                      Add Manually
                    </Link>
                  </div>
                </div>
              ) : recentQuotations.length === 0 ? (
                <div className="dash-empty-box">
                  <p>No quotations match the current search or status filter.</p>
                  <div className="dash-empty-actions">
                    <button
                      type="button"
                      className="btn btn-secondary btn-sm"
                      onClick={() => {
                        setQuoteSearch("");
                        setQuoteStatusFilter("ALL");
                      }}
                    >
                      Reset Filters
                    </button>
                  </div>
                </div>
              ) : (
                <div className="table-wrap">
                  <table className="data-table dash-table">
                    <thead>
                      <tr>
                        <th>Supplier</th>
                        <th>Quote #</th>
                        <th>Date</th>
                        <th className="dash-col-num">Total (INR)</th>
                        <th>Status</th>
                      </tr>
                    </thead>
                    <tbody>
                      {recentQuotations.map((quotation) => {
                        const totalInfo = formatQuotationTotal(quotation);
                        return (
                          <tr key={quotation.id}>
                            <td>
                              <div className="dash-cell-strong">{quotation.supplierName}</div>
                              <div className="dash-cell-sub">
                                {quotation.items.length}{" "}
                                {quotation.items.length === 1 ? "item" : "items"}
                                {quotation.expectedDeliveryDate
                                  ? ` · Del ${formatShortDate(quotation.expectedDeliveryDate)}`
                                  : ""}
                              </div>
                            </td>
                            <td>
                              <Link
                                to={`/quotations?quotationId=${encodeURIComponent(quotation.id)}`}
                                className={
                                  quotation.quotationNumber ? "dash-row-link" : "dash-row-link-muted"
                                }
                              >
                                {quotation.quotationNumber || "Not provided"}
                              </Link>
                            </td>
                            <td className="dash-cell-nowrap">
                              {formatShortDate(quotation.quotationDate)}
                            </td>
                            <td className="dash-col-num tabular-nums">
                              {totalInfo.isComplete ? (
                                <span className="dash-amount-complete">{totalInfo.label}</span>
                              ) : (
                                <div className="dash-amount-incomplete">
                                  <span className="incomplete-tag">{totalInfo.label}</span>
                                  {totalInfo.subtotalHint && (
                                    <span className="dash-cell-sub">{totalInfo.subtotalHint}</span>
                                  )}
                                </div>
                              )}
                            </td>
                            <td>
                              <span className={quotationBadgeClass(quotation.status)}>
                                {quotation.status}
                              </span>
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              )}
            </section>

            {/* Purchase Overview */}
            <section className="card dash-panel-card" aria-label="Purchase Overview">
              <div className="card-header">
                <div>
                  <h3>Purchase Overview</h3>
                  <p className="dash-panel-subtitle">
                    Deliveries and recorded purchase orders
                  </p>
                </div>
                <Link to="/purchases" className="btn btn-secondary btn-sm">
                  View All
                </Link>
              </div>

              <div className="dash-purchase-summary">
                <div className="dash-purchase-pill">
                  <span>Pending Deliveries</span>
                  <strong className="tabular-nums">{metrics.pendingDeliveries}</strong>
                </div>
                <div className="dash-purchase-pill">
                  <span>Delivered</span>
                  <strong className="tabular-nums">{metrics.deliveredPurchases}</strong>
                </div>
                <div className="dash-purchase-pill">
                  <span>Order Value</span>
                  <strong className="tabular-nums">{totalPurchaseValueLabel}</strong>
                </div>
              </div>

              {recentPurchases.length === 0 ? (
                <div className="dash-empty-box">
                  <p>
                    {metrics.confirmedQuotations > 0
                      ? `No purchases recorded yet. You have ${metrics.confirmedQuotations} confirmed quotation${metrics.confirmedQuotations === 1 ? "" : "s"} ready to review, or create a purchase manually.`
                      : "No purchase orders recorded yet. Review confirmed quotations to convert one, or create a new purchase order."}
                  </p>
                  <div className="dash-empty-actions">
                    <Link to="/quotations" className="btn btn-secondary btn-sm">
                      Review Confirmed Quotations
                    </Link>
                    <Link to="/purchases" className="btn btn-primary btn-sm">
                      Create Purchase
                    </Link>
                  </div>
                </div>
              ) : (
                <div className="table-wrap">
                  <table className="data-table dash-table">
                    <thead>
                      <tr>
                        <th>Supplier / Order</th>
                        <th>Delivery</th>
                        <th className="dash-col-num">Amount</th>
                        <th>Status</th>
                      </tr>
                    </thead>
                    <tbody>
                      {recentPurchases.map((purchase) => (
                        <tr key={purchase.id}>
                          <td>
                            <div className="dash-cell-strong">{purchase.supplierName}</div>
                            <div className="dash-cell-sub">
                              <Link
                                to={`/purchases?purchaseId=${encodeURIComponent(purchase.id)}`}
                                className={
                                  purchase.purchaseNumber ? "dash-row-link" : "dash-row-link-muted"
                                }
                              >
                                {purchase.purchaseNumber || "Not provided"}
                              </Link>{" "}
                              · {formatShortDate(purchase.purchaseDate)}
                            </div>
                          </td>
                          <td className="dash-cell-nowrap">{formatPurchaseDelivery(purchase)}</td>
                          <td className="dash-col-num tabular-nums">
                            {formatInr(purchase.totalAmount, "Pending")}
                          </td>
                          <td>
                            <span className={purchaseBadgeClass(purchase.status)}>
                              {formatPurchaseStatusLabel(purchase.status)}
                            </span>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </section>
          </div>
        </>
      )}

      {/* 7. System Information */}
      <section className="dash-system-card" aria-label="System Information">
        <div className="dash-system-header">
          <div className="dash-system-title">
            <span>System Information</span>
            <span className="dash-system-caption">
              Live probe of Frontend (/health), Backend (/api/health), PostgreSQL & AI Service
            </span>
          </div>
          <div className="dash-system-actions">
            <button
              type="button"
              className="btn btn-secondary btn-sm"
              disabled={healthLoading}
              onClick={() => void checkHealth()}
            >
              {healthLoading ? "Checking..." : "Check Status"}
            </button>
            <StatusBadge
              status={healthLoading ? "LOADING" : (systemHealth?.overallStatus ?? "DOWN")}
            />
          </div>
        </div>

        <div className="dash-system-grid">
          <div className="dash-system-node">
            <div>
              <div className="dash-system-node-name">Frontend UI</div>
              <div className="dash-system-node-detail">
                {healthLoading
                  ? "Checking /health..."
                  : (systemHealth?.frontend.detail ?? "Status unavailable")}
              </div>
            </div>
            <StatusBadge
              status={healthLoading ? "LOADING" : (systemHealth?.frontend.status ?? "DOWN")}
            />
          </div>

          <div className="dash-system-node">
            <div>
              <div className="dash-system-node-name">Backend API</div>
              <div className="dash-system-node-detail">
                {healthLoading
                  ? "Checking /api/health..."
                  : (systemHealth?.backend.detail ?? "Status unavailable")}
              </div>
            </div>
            <StatusBadge
              status={healthLoading ? "LOADING" : (systemHealth?.backend.status ?? "DOWN")}
            />
          </div>

          <div className="dash-system-node">
            <div>
              <div className="dash-system-node-name">PostgreSQL DB</div>
              <div className="dash-system-node-detail">
                {healthLoading
                  ? "Checking via backend..."
                  : (systemHealth?.database.detail ?? "Status unavailable")}
              </div>
            </div>
            <StatusBadge
              status={healthLoading ? "LOADING" : (systemHealth?.database.status ?? "UNKNOWN")}
            />
          </div>

          <div className="dash-system-node">
            <div>
              <div className="dash-system-node-name">FastAPI AI Service</div>
              <div className="dash-system-node-detail">
                {healthLoading
                  ? "Checking via backend..."
                  : (systemHealth?.aiService.detail ?? "Status unavailable")}
              </div>
            </div>
            <StatusBadge
              status={healthLoading ? "LOADING" : (systemHealth?.aiService.status ?? "UNKNOWN")}
            />
          </div>
        </div>
      </section>
    </div>
  );
}
