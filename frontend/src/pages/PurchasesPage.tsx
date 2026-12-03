import { useCallback, useEffect, useState, type FormEvent } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { parseApiError } from "../api/authApi";
import { listProductsApi } from "../api/productApi";
import {
  createPurchaseApi,
  getPurchaseApi,
  listPurchasesApi,
  markPurchaseDeliveredApi,
  updatePurchaseApi,
  updatePurchaseStatusApi,
} from "../api/purchaseApi";
import { listQuotationsApi } from "../api/quotationApi";
import { listSuppliersApi } from "../api/supplierApi";
import { ConfirmDialog } from "../components/ConfirmDialog";
import { ErrorMessage } from "../components/ErrorMessage";
import { LoadingSpinner } from "../components/LoadingSpinner";
import { StatusBadge } from "../components/StatusBadge";
import { EmptyState } from "../components/ui/EmptyState";
import { NoActiveBusinessCard } from "../components/ui/NoActiveBusinessCard";
import { PageHeader } from "../components/ui/PageHeader";
import { SuccessBanner } from "../components/ui/SuccessBanner";
import { useBusiness } from "../context/BusinessContext";
import { PRODUCT_UNITS, type Product, type ProductUnit } from "../types/product";
import type {
  Purchase,
  PurchaseItemPayload,
  PurchaseStatus,
} from "../types/purchase";
import type { Quotation } from "../types/quotation";
import type { Supplier } from "../types/supplier";
import { formatInr } from "../utils/formatters";

interface ItemDraft {
  productId: string;
  quantity: string;
  unit: ProductUnit;
  unitPrice: string;
}

const EMPTY_ITEM: ItemDraft = {
  productId: "",
  quantity: "",
  unit: "BAG",
  unitPrice: "",
};

const DECIMAL_4_RE = /^\d+(\.\d{1,4})?$/;
const DECIMAL_2_RE = /^\d+(\.\d{1,2})?$/;

function todayIso(): string {
  return new Date().toISOString().slice(0, 10);
}

function isTerminalStatus(status: PurchaseStatus): boolean {
  return status === "DELIVERED" || status === "CANCELLED";
}

export function PurchasesPage() {
  const { activeBusiness } = useBusiness();
  const businessId = activeBusiness?.id;
  const [searchParams] = useSearchParams();
  const requestedPurchaseId = searchParams.get("purchaseId");

  const [purchases, setPurchases] = useState<Purchase[]>([]);
  const [suppliers, setSuppliers] = useState<Supplier[]>([]);
  const [products, setProducts] = useState<Product[]>([]);
  const [quotations, setQuotations] = useState<Quotation[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [createOpen, setCreateOpen] = useState(false);
  const [supplierId, setSupplierId] = useState("");
  const [quotationId, setQuotationId] = useState("");
  const [purchaseNumber, setPurchaseNumber] = useState("");
  const [purchaseDate, setPurchaseDate] = useState(todayIso);
  const [expectedDeliveryDate, setExpectedDeliveryDate] = useState("");
  const [notes, setNotes] = useState("");
  const [items, setItems] = useState<ItemDraft[]>([{ ...EMPTY_ITEM }]);
  const [formError, setFormError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const [editingPurchase, setEditingPurchase] = useState<Purchase | null>(null);
  const [editExpectedDate, setEditExpectedDate] = useState("");
  const [editNotes, setEditNotes] = useState("");
  const [editError, setEditError] = useState<string | null>(null);

  const [selectedDetails, setSelectedDetails] = useState<Purchase | null>(null);
  const [detailsLoading, setDetailsLoading] = useState(false);
  const [detailsError, setDetailsError] = useState<string | null>(null);

  const [deliverTarget, setDeliverTarget] = useState<Purchase | null>(null);
  const [actualDeliveryDate, setActualDeliveryDate] = useState(todayIso);
  const [cancelTarget, setCancelTarget] = useState<Purchase | null>(null);
  const [updatingStatus, setUpdatingStatus] = useState(false);
  const [statusMessage, setStatusMessage] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    if (!businessId) return;
    setLoading(true);
    setError(null);
    try {
      const [purchaseList, supplierList, productList, quotationList] = await Promise.all([
        listPurchasesApi(businessId),
        listSuppliersApi(businessId),
        listProductsApi(businessId),
        listQuotationsApi(businessId),
      ]);
      setPurchases(purchaseList);
      setSuppliers(supplierList.filter((s) => s.active));
      setProducts(productList.filter((p) => p.active));
      setQuotations(quotationList);
    } catch (err) {
      setError(parseApiError(err, "Failed to load purchases.").message);
    } finally {
      setLoading(false);
    }
  }, [businessId]);

  const handleViewDetails = useCallback(async (id: string) => {
    if (!businessId) return;
    setDetailsLoading(true);
    setDetailsError(null);
    try {
      const details = await getPurchaseApi(id, businessId);
      setSelectedDetails(details);
    } catch (err) {
      setDetailsError(parseApiError(err, "Unable to load purchase details.").message);
    } finally {
      setDetailsLoading(false);
    }
  }, [businessId]);

  useEffect(() => {
    setCreateOpen(false);
    setEditingPurchase(null);
    if (!businessId) {
      setSelectedDetails(null);
      setPurchases([]);
      setSuppliers([]);
      setProducts([]);
      setQuotations([]);
      return;
    }

    void loadData();
    if (requestedPurchaseId) {
      void handleViewDetails(requestedPurchaseId);
    } else {
      setSelectedDetails(null);
    }
  }, [businessId, handleViewDetails, loadData, requestedPurchaseId]);

  const supplierQuotations = quotations.filter((q) => q.supplierId === supplierId);

  const openCreateForm = () => {
    setEditingPurchase(null);
    const defaultSupplierId = suppliers[0]?.id ?? "";
    setSupplierId(defaultSupplierId);
    setQuotationId("");
    setPurchaseNumber("");
    setPurchaseDate(todayIso());
    setExpectedDeliveryDate("");
    setNotes("");
    setItems([
      {
        ...EMPTY_ITEM,
        productId: products[0]?.id ?? "",
        unit: products[0]?.unit ?? "BAG",
      },
    ]);
    setFormError(null);
    setCreateOpen(true);
  };

  const handleSupplierChange = (nextSupplierId: string) => {
    setSupplierId(nextSupplierId);
    setQuotationId("");
  };

  const handleQuotationChange = (nextQuotationId: string) => {
    setQuotationId(nextQuotationId);
    if (!nextQuotationId) return;
    const selectedQuotation = quotations.find((q) => q.id === nextQuotationId);
    if (!selectedQuotation) return;
    if (selectedQuotation.expectedDeliveryDate) {
      setExpectedDeliveryDate(selectedQuotation.expectedDeliveryDate);
    }
    if (selectedQuotation.items.length > 0) {
      setItems(
        selectedQuotation.items.map((item) => ({
          productId: item.productId,
          quantity: String(item.quantity),
          unit: item.unit,
          unitPrice: String(item.unitPrice),
        })),
      );
    }
  };

  const handleProductChange = (index: number, nextProductId: string) => {
    const product = products.find((p) => p.id === nextProductId);
    setItems((prev) =>
      prev.map((row, idx) =>
        idx === index
          ? { ...row, productId: nextProductId, unit: product ? product.unit : row.unit }
          : row,
      ),
    );
  };

  const updateItemField = <K extends keyof ItemDraft>(
    index: number,
    field: K,
    value: ItemDraft[K],
  ) => {
    setItems((prev) =>
      prev.map((row, idx) => (idx === index ? { ...row, [field]: value } : row)),
    );
  };

  const addItemRow = () => {
    setItems((prev) => [...prev, { ...EMPTY_ITEM }]);
  };

  const removeItemRow = (index: number) => {
    setItems((prev) => (prev.length <= 1 ? prev : prev.filter((_, idx) => idx !== index)));
  };

  const validateAndBuildItems = (): PurchaseItemPayload[] | null => {
    if (!supplierId) {
      setFormError("Please select a supplier.");
      return null;
    }
    if (!purchaseDate) {
      setFormError("Purchase date is required.");
      return null;
    }
    if (items.length === 0) {
      setFormError("At least one purchase item is required.");
      return null;
    }

    const payloadItems: PurchaseItemPayload[] = [];
    for (let i = 0; i < items.length; i += 1) {
      const row = items[i];
      if (!row.productId) {
        setFormError(`Row ${i + 1}: Select a product.`);
        return null;
      }
      const qty = row.quantity.trim();
      if (!DECIMAL_4_RE.test(qty) || Number(qty) <= 0) {
        setFormError(`Row ${i + 1}: Quantity must be greater than zero.`);
        return null;
      }
      const price = row.unitPrice.trim();
      if (!DECIMAL_2_RE.test(price)) {
        setFormError(`Row ${i + 1}: Unit price must be a non-negative decimal.`);
        return null;
      }
      payloadItems.push({
        productId: row.productId,
        quantity: qty,
        unit: row.unit,
        unitPrice: price,
      });
    }
    return payloadItems;
  };

  const handleCreateSubmit = async (event: FormEvent) => {
    event.preventDefault();
    if (!businessId) return;
    setFormError(null);
    setStatusMessage(null);

    const payloadItems = validateAndBuildItems();
    if (!payloadItems) return;

    setSaving(true);
    try {
      const created = await createPurchaseApi({
        businessId,
        supplierId,
        quotationId: quotationId || undefined,
        purchaseNumber: purchaseNumber.trim() || undefined,
        purchaseDate,
        expectedDeliveryDate: expectedDeliveryDate || undefined,
        notes: notes.trim() || undefined,
        items: payloadItems,
      });
      setStatusMessage(`Created purchase for "${created.supplierName}".`);
      setSelectedDetails(created);
      setCreateOpen(false);
      await loadData();
    } catch (err) {
      setFormError(parseApiError(err, "Unable to create purchase.").message);
    } finally {
      setSaving(false);
    }
  };

  const openEditPending = (purchase: Purchase) => {
    if (purchase.status !== "PENDING") return;
    setCreateOpen(false);
    setEditingPurchase(purchase);
    setEditExpectedDate(purchase.expectedDeliveryDate ?? "");
    setEditNotes(purchase.notes ?? "");
    setEditError(null);
  };

  const handleEditSubmit = async (event: FormEvent) => {
    event.preventDefault();
    if (!businessId || !editingPurchase) return;
    setEditError(null);
    setStatusMessage(null);
    setSaving(true);
    try {
      const updated = await updatePurchaseApi(editingPurchase.id, businessId, {
        expectedDeliveryDate: editExpectedDate || undefined,
        notes: editNotes.trim() || undefined,
      });
      setStatusMessage(`Updated pending purchase for "${updated.supplierName}".`);
      if (selectedDetails?.id === updated.id) {
        setSelectedDetails(updated);
      }
      setEditingPurchase(null);
      await loadData();
    } catch (err) {
      setEditError(parseApiError(err, "Unable to update purchase.").message);
    } finally {
      setSaving(false);
    }
  };

  const handleStatusChange = async (purchase: Purchase, nextStatus: PurchaseStatus) => {
    if (!businessId) return;
    if (nextStatus === "CANCELLED") {
      setCancelTarget(purchase);
      return;
    }
    if (nextStatus === "DELIVERED") {
      setActualDeliveryDate(todayIso());
      setDeliverTarget(purchase);
      return;
    }
    setUpdatingStatus(true);
    setActionError(null);
    setStatusMessage(null);
    try {
      const updated = await updatePurchaseStatusApi(purchase.id, businessId, nextStatus);
      setStatusMessage(`Purchase status updated to ${updated.status}.`);
      if (selectedDetails?.id === updated.id) {
        setSelectedDetails(updated);
      }
      await loadData();
    } catch (err) {
      setActionError(parseApiError(err, "Unable to update purchase status.").message);
    } finally {
      setUpdatingStatus(false);
    }
  };

  const handleRecordDelivery = async (event: FormEvent) => {
    event.preventDefault();
    if (!businessId || !deliverTarget) return;
    setUpdatingStatus(true);
    setActionError(null);
    setStatusMessage(null);
    try {
      const updated = await markPurchaseDeliveredApi(
        deliverTarget.id,
        businessId,
        actualDeliveryDate || undefined,
      );
      setStatusMessage(
        `Recorded delivery for "${updated.supplierName}" on ${updated.actualDeliveryDate}.`,
      );
      if (selectedDetails?.id === updated.id) {
        setSelectedDetails(updated);
      }
      setDeliverTarget(null);
      await loadData();
    } catch (err) {
      setActionError(parseApiError(err, "Unable to record delivery.").message);
      setDeliverTarget(null);
    } finally {
      setUpdatingStatus(false);
    }
  };

  const handleConfirmCancel = async () => {
    if (!businessId || !cancelTarget) return;
    setUpdatingStatus(true);
    setActionError(null);
    setStatusMessage(null);
    try {
      const updated = await updatePurchaseStatusApi(
        cancelTarget.id,
        businessId,
        "CANCELLED",
      );
      setStatusMessage(`Cancelled purchase for "${updated.supplierName}".`);
      if (selectedDetails?.id === updated.id) {
        setSelectedDetails(updated);
      }
      setCancelTarget(null);
      await loadData();
    } catch (err) {
      setActionError(parseApiError(err, "Unable to cancel purchase.").message);
      setCancelTarget(null);
    } finally {
      setUpdatingStatus(false);
    }
  };

  if (!activeBusiness) {
    return (
      <NoActiveBusinessCard moduleDescription="Select or create a business first to manage purchases." />
    );
  }

  return (
    <div className="page-container">
      <PageHeader
        title="Purchases"
        subtitle={
          <>
            Purchase orders and deliveries for <strong>{activeBusiness.businessName}</strong>
          </>
        }
        actions={
          <button
            type="button"
            className="btn btn-primary"
            onClick={openCreateForm}
            disabled={suppliers.length === 0 || products.length === 0}
          >
            + New Purchase
          </button>
        }
      />

      {!loading && (suppliers.length === 0 || products.length === 0) && (
        <div className="card section-gap">
          <p className="copy">
            Add at least one active supplier and one active product before creating a purchase.
          </p>
        </div>
      )}

      <SuccessBanner message={statusMessage} onDismiss={() => setStatusMessage(null)} />

      {actionError && (
        <div className="section-gap">
          <ErrorMessage title="Action failed" message={actionError} />
        </div>
      )}

      {createOpen && (
        <section className="card section-gap" aria-label="Create purchase">
          <div className="card-header">
            <h3>Create Purchase</h3>
            <button
              type="button"
              className="btn btn-secondary btn-sm"
              onClick={() => setCreateOpen(false)}
            >
              Cancel
            </button>
          </div>

          {formError && (
            <div className="section-gap-sm">
              <ErrorMessage title="Please check the form" message={formError} />
            </div>
          )}

          <form onSubmit={(e) => void handleCreateSubmit(e)} noValidate>
            <div className="form-grid">
              <div className="form-field">
                <label htmlFor="p-supplier">Supplier *</label>
                <select
                  id="p-supplier"
                  value={supplierId}
                  onChange={(e) => handleSupplierChange(e.target.value)}
                  disabled={saving}
                >
                  <option value="">Select supplier</option>
                  {suppliers.map((s) => (
                    <option key={s.id} value={s.id}>
                      {s.supplierName} ({s.phoneNumber})
                    </option>
                  ))}
                </select>
              </div>

              <div className="form-field">
                <label htmlFor="p-quotation">Linked quotation (optional)</label>
                <select
                  id="p-quotation"
                  value={quotationId}
                  onChange={(e) => handleQuotationChange(e.target.value)}
                  disabled={saving || !supplierId}
                >
                  <option value="">None (direct purchase)</option>
                  {supplierQuotations.map((q) => (
                    <option key={q.id} value={q.id}>
                      {q.quotationDate} · {q.status} · {formatInr(q.subtotal)}
                    </option>
                  ))}
                </select>
              </div>

              <div className="form-field">
                <label htmlFor="p-number">Purchase number</label>
                <input
                  id="p-number"
                  type="text"
                  value={purchaseNumber}
                  onChange={(e) => setPurchaseNumber(e.target.value)}
                  placeholder="Optional PO #"
                  disabled={saving}
                />
              </div>

              <div className="form-field">
                <label htmlFor="p-date">Purchase date *</label>
                <input
                  id="p-date"
                  type="date"
                  value={purchaseDate}
                  onChange={(e) => setPurchaseDate(e.target.value)}
                  disabled={saving}
                />
              </div>

              <div className="form-field">
                <label htmlFor="p-expected">Expected delivery date</label>
                <input
                  id="p-expected"
                  type="date"
                  value={expectedDeliveryDate}
                  onChange={(e) => setExpectedDeliveryDate(e.target.value)}
                  disabled={saving}
                />
              </div>

              <div className="form-field">
                <label htmlFor="p-notes">Notes</label>
                <input
                  id="p-notes"
                  type="text"
                  value={notes}
                  onChange={(e) => setNotes(e.target.value)}
                  placeholder="Delivery instructions..."
                  disabled={saving}
                />
              </div>
            </div>

            <div className="section-gap">
              <div className="card-header">
                <h3>Purchase Items</h3>
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={addItemRow}
                  disabled={saving}
                >
                  + Add Item
                </button>
              </div>

              <div className="items-stack">
                {items.map((item, idx) => (
                  <div key={idx} className="item-row-card">
                    <div className="form-grid">
                      <div className="form-field">
                        <label htmlFor={`p-item-prod-${idx}`}>Product *</label>
                        <select
                          id={`p-item-prod-${idx}`}
                          value={item.productId}
                          onChange={(e) => handleProductChange(idx, e.target.value)}
                          disabled={saving}
                        >
                          <option value="">Select product</option>
                          {products.map((p) => (
                            <option key={p.id} value={p.id}>
                              {p.productName} ({p.unit})
                            </option>
                          ))}
                        </select>
                      </div>

                      <div className="form-field">
                        <label htmlFor={`p-item-qty-${idx}`}>Quantity *</label>
                        <input
                          id={`p-item-qty-${idx}`}
                          type="text"
                          inputMode="decimal"
                          value={item.quantity}
                          onChange={(e) => updateItemField(idx, "quantity", e.target.value)}
                          placeholder="e.g. 50"
                          disabled={saving}
                        />
                      </div>

                      <div className="form-field">
                        <label htmlFor={`p-item-unit-${idx}`}>Unit *</label>
                        <select
                          id={`p-item-unit-${idx}`}
                          value={item.unit}
                          onChange={(e) =>
                            updateItemField(idx, "unit", e.target.value as ProductUnit)
                          }
                          disabled={saving}
                        >
                          {PRODUCT_UNITS.map((u) => (
                            <option key={u} value={u}>
                              {u}
                            </option>
                          ))}
                        </select>
                      </div>

                      <div className="form-field">
                        <label htmlFor={`p-item-price-${idx}`}>Unit price (₹) *</label>
                        <input
                          id={`p-item-price-${idx}`}
                          type="text"
                          inputMode="decimal"
                          value={item.unitPrice}
                          onChange={(e) => updateItemField(idx, "unitPrice", e.target.value)}
                          placeholder="e.g. 340.00"
                          disabled={saving}
                        />
                      </div>
                    </div>

                    {items.length > 1 && (
                      <div style={{ marginTop: "0.65rem", textAlign: "right" }}>
                        <button
                          type="button"
                          className="btn btn-danger btn-sm"
                          onClick={() => removeItemRow(idx)}
                          disabled={saving}
                        >
                          Remove Item
                        </button>
                      </div>
                    )}
                  </div>
                ))}
              </div>
            </div>

            <div className="form-actions section-gap">
              <button
                type="button"
                className="btn btn-secondary"
                onClick={() => setCreateOpen(false)}
                disabled={saving}
              >
                Cancel
              </button>
              <button type="submit" className="btn btn-primary" disabled={saving}>
                {saving ? "Creating..." : "Create Purchase"}
              </button>
            </div>
          </form>
        </section>
      )}

      {editingPurchase && (
        <section className="card section-gap" aria-label="Edit pending purchase">
          <div className="card-header">
            <h3>Edit Pending Purchase ({editingPurchase.supplierName})</h3>
            <button
              type="button"
              className="btn btn-secondary btn-sm"
              onClick={() => setEditingPurchase(null)}
            >
              Cancel
            </button>
          </div>
          {editError && (
            <div className="section-gap-sm">
              <ErrorMessage title="Update failed" message={editError} />
            </div>
          )}
          <form className="form-grid" onSubmit={(e) => void handleEditSubmit(e)}>
            <div className="form-field">
              <label htmlFor="edit-expected">Expected delivery date</label>
              <input
                id="edit-expected"
                type="date"
                value={editExpectedDate}
                onChange={(e) => setEditExpectedDate(e.target.value)}
                disabled={saving}
              />
            </div>
            <div className="form-field">
              <label htmlFor="edit-notes">Notes</label>
              <input
                id="edit-notes"
                type="text"
                value={editNotes}
                onChange={(e) => setEditNotes(e.target.value)}
                disabled={saving}
              />
            </div>
            <div className="form-actions form-field-full">
              <button
                type="button"
                className="btn btn-secondary"
                onClick={() => setEditingPurchase(null)}
                disabled={saving}
              >
                Cancel
              </button>
              <button type="submit" className="btn btn-primary" disabled={saving}>
                {saving ? "Saving..." : "Save Changes"}
              </button>
            </div>
          </form>
        </section>
      )}

      {deliverTarget && (
        <section className="card section-gap" aria-label="Record delivery">
          <div className="card-header">
            <h3>Record Delivery ({deliverTarget.supplierName})</h3>
            <button
              type="button"
              className="btn btn-secondary btn-sm"
              onClick={() => setDeliverTarget(null)}
            >
              Cancel
            </button>
          </div>
          <form className="form-grid" onSubmit={(e) => void handleRecordDelivery(e)}>
            <div className="form-field">
              <label htmlFor="actual-delivery-date">Actual delivery date</label>
              <input
                id="actual-delivery-date"
                type="date"
                value={actualDeliveryDate}
                onChange={(e) => setActualDeliveryDate(e.target.value)}
                disabled={updatingStatus}
              />
            </div>
            <div className="form-actions form-field-full">
              <button
                type="button"
                className="btn btn-secondary"
                onClick={() => setDeliverTarget(null)}
                disabled={updatingStatus}
              >
                Cancel
              </button>
              <button type="submit" className="btn btn-primary" disabled={updatingStatus}>
                {updatingStatus ? "Recording..." : "Mark as Delivered"}
              </button>
            </div>
          </form>
        </section>
      )}

      {loading ? (
        <div className="card section-gap">
          <LoadingSpinner label="Loading purchases..." />
        </div>
      ) : error ? (
        <div className="section-gap">
          <ErrorMessage
            title="Could not load purchases"
            message={error}
            onRetry={() => void loadData()}
          />
        </div>
      ) : purchases.length === 0 ? (
        <EmptyState
          className="card empty-state section-gap"
          title="No purchases recorded yet"
          description="Convert a confirmed supplier quotation into a purchase order, or create one manually to track deliveries and totals."
          action={
            <>
              <Link to="/quotations" className="btn btn-secondary">
                Review Confirmed Quotations
              </Link>
              <button
                type="button"
                className="btn btn-primary"
                onClick={openCreateForm}
                disabled={suppliers.length === 0 || products.length === 0}
              >
                + New Purchase
              </button>
            </>
          }
        />
      ) : (
        <div className="business-grid section-gap">
          {purchases.map((purchase) => {
            const terminal = isTerminalStatus(purchase.status);
            return (
              <article key={purchase.id} className="card business-card">
                <div className="business-card-top">
                  <div>
                    <h3 className="business-card-title">{purchase.supplierName}</h3>
                    <p className="business-card-type">
                      {purchase.purchaseNumber ? `#${purchase.purchaseNumber} · ` : ""}
                      {purchase.purchaseDate}
                    </p>
                  </div>
                  <StatusBadge
                    status={purchase.status}
                    label={purchase.status.replace(/_/g, " ")}
                    variant={
                      purchase.status === "DELIVERED"
                        ? "success"
                        : purchase.status === "CANCELLED"
                          ? "danger"
                          : "warning"
                    }
                  />
                </div>

                <dl className="business-meta">
                  <div>
                    <dt>Total Amount</dt>
                    <dd className="tabular-nums">{formatInr(purchase.totalAmount)}</dd>
                  </div>
                  <div>
                    <dt>Expected Delivery</dt>
                    <dd>{purchase.expectedDeliveryDate || "—"}</dd>
                  </div>
                  <div>
                    <dt>Actual Delivery</dt>
                    <dd>{purchase.actualDeliveryDate || "—"}</dd>
                  </div>
                </dl>

                <div className="business-card-actions">
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    onClick={() => void handleViewDetails(purchase.id)}
                  >
                    Details
                  </button>
                  {purchase.status === "PENDING" && (
                    <button
                      type="button"
                      className="btn btn-secondary btn-sm"
                      onClick={() => openEditPending(purchase)}
                    >
                      Edit
                    </button>
                  )}
                  {!terminal && (
                    <>
                      <button
                        type="button"
                        className="btn btn-primary btn-sm"
                        onClick={() => {
                          setActualDeliveryDate(todayIso());
                          setDeliverTarget(purchase);
                        }}
                        disabled={updatingStatus}
                      >
                        Record Delivery
                      </button>
                      <select
                        aria-label={`Change status for ${purchase.supplierName}`}
                        className="status-select"
                        value=""
                        disabled={updatingStatus}
                        onChange={(e) => {
                          const next = e.target.value as PurchaseStatus;
                          if (next) void handleStatusChange(purchase, next);
                        }}
                      >
                        <option value="">Change Status...</option>
                        {purchase.status !== "CONFIRMED" && (
                          <option value="CONFIRMED">Confirm</option>
                        )}
                        {purchase.status !== "PARTIALLY_DELIVERED" && (
                          <option value="PARTIALLY_DELIVERED">Partially Delivered</option>
                        )}
                        <option value="DELIVERED">Delivered</option>
                        <option value="CANCELLED">Cancel Purchase</option>
                      </select>
                    </>
                  )}
                </div>
              </article>
            );
          })}
        </div>
      )}

      {(detailsLoading || detailsError || selectedDetails) && (
        <section className="card section-gap" aria-label="Purchase details">
          <div className="card-header">
            <h3>Purchase Details</h3>
            <button
              type="button"
              className="btn btn-secondary btn-sm"
              onClick={() => {
                setSelectedDetails(null);
                setDetailsError(null);
              }}
            >
              Close
            </button>
          </div>
          {detailsLoading ? (
            <LoadingSpinner label="Loading purchase details..." inline />
          ) : detailsError ? (
            <ErrorMessage title="Could not load details" message={detailsError} />
          ) : (
            selectedDetails && (
              <div>
                <dl className="details-grid">
                  <div>
                    <dt>Supplier</dt>
                    <dd>{selectedDetails.supplierName}</dd>
                  </div>
                  <div>
                    <dt>Status</dt>
                    <dd>{selectedDetails.status}</dd>
                  </div>
                  <div>
                    <dt>Purchase Date</dt>
                    <dd>{selectedDetails.purchaseDate}</dd>
                  </div>
                  <div>
                    <dt>Expected Delivery</dt>
                    <dd>{selectedDetails.expectedDeliveryDate || "—"}</dd>
                  </div>
                  <div>
                    <dt>Actual Delivery</dt>
                    <dd>{selectedDetails.actualDeliveryDate || "—"}</dd>
                  </div>
                  <div>
                    <dt>Total Amount</dt>
                    <dd>
                      <strong>{formatInr(selectedDetails.totalAmount)}</strong>
                    </dd>
                  </div>
                </dl>

                {selectedDetails.notes && (
                  <p className="card-note-copy section-gap">
                    <strong>Notes:</strong> {selectedDetails.notes}
                  </p>
                )}

                <div className="table-wrap section-gap">
                  <table className="data-table">
                    <thead>
                      <tr>
                        <th>Product</th>
                        <th>Qty</th>
                        <th>Unit</th>
                        <th>Unit Price</th>
                        <th>Line Total</th>
                      </tr>
                    </thead>
                    <tbody>
                      {selectedDetails.items.map((item) => (
                        <tr key={item.id}>
                          <td>{item.productName}</td>
                          <td>{item.quantity}</td>
                          <td>{item.unit}</td>
                          <td>{formatInr(item.unitPrice)}</td>
                          <td>{formatInr(item.lineTotal)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>
            )
          )}
        </section>
      )}

      <ConfirmDialog
        open={Boolean(cancelTarget)}
        title="Cancel purchase"
        message={
          cancelTarget
            ? `Are you sure you want to cancel the purchase from "${cancelTarget.supplierName}"? Cancelled purchases cannot be edited or delivered.`
            : ""
        }
        confirmLabel="Cancel Purchase"
        variant="danger"
        loading={updatingStatus}
        onConfirm={() => void handleConfirmCancel()}
        onCancel={() => setCancelTarget(null)}
      />
    </div>
  );
}
