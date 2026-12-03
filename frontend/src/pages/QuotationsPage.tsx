import { useCallback, useEffect, useState, type FormEvent } from "react";
import { Link, useLocation, useSearchParams } from "react-router-dom";
import { parseApiError } from "../api/authApi";
import { listProductsApi } from "../api/productApi";
import {
  confirmQuotationApi,
  createQuotationApi,
  getQuotationApi,
  listQuotationsApi,
  rejectQuotationApi,
  updateQuotationApi,
} from "../api/quotationApi";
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
  Quotation,
  QuotationItemPayload,
  QuotationStatus,
} from "../types/quotation";
import type { Supplier } from "../types/supplier";
import { formatInr } from "../utils/formatters";

interface ItemDraft {
  productId: string;
  quantity: string;
  unit: ProductUnit;
  unitPrice: string;
  notes: string;
}

const EMPTY_ITEM: ItemDraft = {
  productId: "",
  quantity: "",
  unit: "BAG",
  unitPrice: "",
  notes: "",
};

const DECIMAL_4_RE = /^\d+(\.\d{1,4})?$/;
const DECIMAL_2_RE = /^\d+(\.\d{1,2})?$/;

function todayIso(): string {
  return new Date().toISOString().slice(0, 10);
}

export function QuotationsPage() {
  const { activeBusiness } = useBusiness();
  const businessId = activeBusiness?.id;
  const [searchParams] = useSearchParams();
  const location = useLocation();
  const requestedQuotationId = searchParams.get("quotationId");
  const navigationState = location.state as
    | { savedQuotation?: Quotation; statusMessage?: string }
    | null;

  const [quotations, setQuotations] = useState<Quotation[]>([]);
  const [suppliers, setSuppliers] = useState<Supplier[]>([]);
  const [products, setProducts] = useState<Product[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [formOpen, setFormOpen] = useState(false);
  const [editingQuotation, setEditingQuotation] = useState<Quotation | null>(null);
  const [supplierId, setSupplierId] = useState("");
  const [quotationNumber, setQuotationNumber] = useState("");
  const [quotationDate, setQuotationDate] = useState(todayIso);
  const [expectedDeliveryDate, setExpectedDeliveryDate] = useState("");
  const [transportCharge, setTransportCharge] = useState("");
  const [otherCharges, setOtherCharges] = useState("");
  const [discountAmount, setDiscountAmount] = useState("");
  const [notes, setNotes] = useState("");
  const [items, setItems] = useState<ItemDraft[]>([{ ...EMPTY_ITEM }]);
  const [formError, setFormError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const [selectedDetails, setSelectedDetails] = useState<Quotation | null>(null);
  const [detailsLoading, setDetailsLoading] = useState(false);
  const [detailsError, setDetailsError] = useState<string | null>(null);

  const [statusAction, setStatusAction] = useState<{
    quotation: Quotation;
    type: "confirm" | "reject";
  } | null>(null);
  const [updatingStatus, setUpdatingStatus] = useState(false);
  const [statusMessage, setStatusMessage] = useState<string | null>(
    () => navigationState?.statusMessage ?? null,
  );
  const [actionError, setActionError] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    if (!businessId) return;
    setLoading(true);
    setError(null);
    try {
      const [quotationList, supplierList, productList] = await Promise.all([
        listQuotationsApi(businessId),
        listSuppliersApi(businessId),
        listProductsApi(businessId),
      ]);
      setQuotations(quotationList);
      setSuppliers(supplierList.filter((s) => s.active));
      setProducts(productList.filter((p) => p.active));
    } catch (err) {
      setError(parseApiError(err, "Failed to load quotations.").message);
    } finally {
      setLoading(false);
    }
  }, [businessId]);

  const handleViewDetails = useCallback(async (id: string) => {
    if (!businessId) return;
    setDetailsLoading(true);
    setDetailsError(null);
    try {
      const details = await getQuotationApi(id, businessId);
      setSelectedDetails(details);
    } catch (err) {
      setDetailsError(parseApiError(err, "Unable to load quotation details.").message);
    } finally {
      setDetailsLoading(false);
    }
  }, [businessId]);

  useEffect(() => {
    setFormOpen(false);
    if (!businessId) {
      setSelectedDetails(null);
      setQuotations([]);
      setSuppliers([]);
      setProducts([]);
      return;
    }

    void loadData();
    if (requestedQuotationId) {
      if (
        navigationState?.savedQuotation &&
        navigationState.savedQuotation.id === requestedQuotationId &&
        navigationState.savedQuotation.businessId === businessId
      ) {
        setSelectedDetails(navigationState.savedQuotation);
        setDetailsError(null);
      } else {
        void handleViewDetails(requestedQuotationId);
      }
    } else {
      setSelectedDetails(null);
    }
  }, [businessId, handleViewDetails, loadData, navigationState, requestedQuotationId]);

  const openCreateForm = () => {
    setEditingQuotation(null);
    setSupplierId(suppliers[0]?.id ?? "");
    setQuotationNumber("");
    setQuotationDate(todayIso());
    setExpectedDeliveryDate("");
    setTransportCharge("");
    setOtherCharges("");
    setDiscountAmount("");
    setNotes("");
    setItems([
      {
        ...EMPTY_ITEM,
        productId: products[0]?.id ?? "",
        unit: products[0]?.unit ?? "BAG",
      },
    ]);
    setFormError(null);
    setFormOpen(true);
  };

  const openEditForm = (quotation: Quotation) => {
    if (quotation.status !== "DRAFT") return;
    setEditingQuotation(quotation);
    setSupplierId(quotation.supplierId);
    setQuotationNumber(quotation.quotationNumber ?? "");
    setQuotationDate(quotation.quotationDate);
    setExpectedDeliveryDate(quotation.expectedDeliveryDate ?? "");
    setTransportCharge(
      quotation.transportCharge !== null ? String(quotation.transportCharge) : "",
    );
    setOtherCharges(quotation.otherCharges !== null ? String(quotation.otherCharges) : "");
    setDiscountAmount(
      quotation.discountAmount !== null ? String(quotation.discountAmount) : "",
    );
    setNotes(quotation.notes ?? "");
    setItems(
      quotation.items.map((item) => ({
        productId: item.productId,
        quantity: String(item.quantity),
        unit: item.unit,
        unitPrice: String(item.unitPrice),
        notes: item.notes ?? "",
      })),
    );
    setFormError(null);
    setFormOpen(true);
  };

  const closeForm = () => {
    setFormOpen(false);
    setEditingQuotation(null);
    setFormError(null);
  };

  const handleProductChange = (index: number, nextProductId: string) => {
    const product = products.find((p) => p.id === nextProductId);
    setItems((prev) =>
      prev.map((row, idx) =>
        idx === index
          ? {
              ...row,
              productId: nextProductId,
              unit: product ? product.unit : row.unit,
            }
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

  const validateAndBuildItems = (): QuotationItemPayload[] | null => {
    if (!editingQuotation && !supplierId) {
      setFormError("Please select a supplier.");
      return null;
    }
    if (!quotationDate) {
      setFormError("Quotation date is required.");
      return null;
    }
    if (expectedDeliveryDate && expectedDeliveryDate < quotationDate) {
      setFormError("Expected delivery date cannot be before quotation date.");
      return null;
    }

    const optionalMoneyFields = [
      { label: "Transport charge", value: transportCharge.trim() },
      { label: "Other charges", value: otherCharges.trim() },
      { label: "Discount amount", value: discountAmount.trim() },
    ];
    for (const field of optionalMoneyFields) {
      if (field.value && !DECIMAL_2_RE.test(field.value)) {
        setFormError(`${field.label} must be a non-negative decimal with up to 2 decimal places.`);
        return null;
      }
    }

    if (items.length === 0) {
      setFormError("At least one quotation item is required.");
      return null;
    }

    const seenProducts = new Set<string>();
    const payloadItems: QuotationItemPayload[] = [];
    for (let i = 0; i < items.length; i += 1) {
      const row = items[i];
      if (!row.productId) {
        setFormError(`Row ${i + 1}: Select a product.`);
        return null;
      }
      if (seenProducts.has(row.productId)) {
        setFormError("Duplicate products are not allowed in a single quotation.");
        return null;
      }
      seenProducts.add(row.productId);

      const qty = row.quantity.trim();
      if (!DECIMAL_4_RE.test(qty) || Number(qty) <= 0) {
        setFormError(`Row ${i + 1}: Quantity must be greater than zero (up to 4 decimals).`);
        return null;
      }

      const price = row.unitPrice.trim();
      if (!DECIMAL_2_RE.test(price)) {
        setFormError(`Row ${i + 1}: Unit price must be a non-negative decimal (up to 2 decimals).`);
        return null;
      }

      payloadItems.push({
        productId: row.productId,
        quantity: qty,
        unit: row.unit,
        unitPrice: price,
        notes: row.notes.trim() || undefined,
      });
    }

    return payloadItems;
  };

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault();
    if (!businessId) return;
    setFormError(null);
    setStatusMessage(null);

    const payloadItems = validateAndBuildItems();
    if (!payloadItems) return;

    const basePayload = {
      quotationNumber: quotationNumber.trim() || undefined,
      quotationDate,
      expectedDeliveryDate: expectedDeliveryDate || undefined,
      transportCharge: transportCharge.trim() || null,
      otherCharges: otherCharges.trim() || null,
      discountAmount: discountAmount.trim() || null,
      notes: notes.trim() || undefined,
      items: payloadItems,
    };

    setSaving(true);
    try {
      if (editingQuotation) {
        const updated = await updateQuotationApi(editingQuotation.id, businessId, basePayload);
        setStatusMessage(`Updated draft quotation for "${updated.supplierName}".`);
        if (selectedDetails?.id === updated.id) {
          setSelectedDetails(updated);
        }
      } else {
        const created = await createQuotationApi({
          ...basePayload,
          businessId,
          supplierId,
        });
        setStatusMessage(`Created draft quotation for "${created.supplierName}".`);
        setSelectedDetails(created);
      }
      await loadData();
      closeForm();
    } catch (err) {
      setFormError(parseApiError(err, "Unable to save quotation.").message);
    } finally {
      setSaving(false);
    }
  };

  const handleConfirmStatusChange = async () => {
    if (!businessId || !statusAction) return;
    setUpdatingStatus(true);
    setActionError(null);
    setStatusMessage(null);
    try {
      const updated =
        statusAction.type === "confirm"
          ? await confirmQuotationApi(statusAction.quotation.id, businessId)
          : await rejectQuotationApi(statusAction.quotation.id, businessId);
      setStatusMessage(
        `Quotation for "${updated.supplierName}" marked as ${updated.status}.`,
      );
      if (selectedDetails?.id === updated.id) {
        setSelectedDetails(updated);
      }
      setStatusAction(null);
      await loadData();
    } catch (err) {
      setActionError(parseApiError(err, "Unable to update quotation status.").message);
      setStatusAction(null);
    } finally {
      setUpdatingStatus(false);
    }
  };

  if (!activeBusiness) {
    return (
      <NoActiveBusinessCard moduleDescription="Select or create a business first to manage quotations." />
    );
  }

  return (
    <div className="page-container">
      <PageHeader
        title="Quotations"
        subtitle={
          <>
            Supplier quotations for <strong>{activeBusiness.businessName}</strong>
          </>
        }
        actions={
          <>
            <Link to="/quotations/voice" className="btn btn-secondary">
              Voice Quotation
            </Link>
            <button
              type="button"
              className="btn btn-primary"
              onClick={openCreateForm}
              disabled={suppliers.length === 0 || products.length === 0}
            >
              + New Quotation
            </button>
          </>
        }
      />

      {!loading && (suppliers.length === 0 || products.length === 0) && (
        <div className="card section-gap">
          <p className="copy">
            Add at least one active supplier and one active product before recording a quotation.
          </p>
        </div>
      )}

      <SuccessBanner message={statusMessage} onDismiss={() => setStatusMessage(null)} />

      {actionError && (
        <div className="section-gap">
          <ErrorMessage title="Action failed" message={actionError} />
        </div>
      )}

      {formOpen && (
        <section className="card section-gap" aria-label={editingQuotation ? "Edit quotation" : "Create quotation"}>
          <div className="card-header">
            <h3>{editingQuotation ? "Edit Draft Quotation" : "Create Quotation"}</h3>
            <button type="button" className="btn btn-secondary btn-sm" onClick={closeForm}>
              Cancel
            </button>
          </div>

          {formError && (
            <div className="section-gap-sm">
              <ErrorMessage title="Please check the form" message={formError} />
            </div>
          )}

          <form onSubmit={(e) => void handleSubmit(e)} noValidate>
            <div className="form-grid">
              <div className="form-field">
                <label htmlFor="q-supplier">Supplier *</label>
                <select
                  id="q-supplier"
                  value={supplierId}
                  onChange={(e) => setSupplierId(e.target.value)}
                  disabled={saving || Boolean(editingQuotation)}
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
                <label htmlFor="q-number">Quotation number</label>
                <input
                  id="q-number"
                  type="text"
                  value={quotationNumber}
                  onChange={(e) => setQuotationNumber(e.target.value)}
                  placeholder="Optional reference #"
                  disabled={saving}
                />
              </div>

              <div className="form-field">
                <label htmlFor="q-date">Quotation date *</label>
                <input
                  id="q-date"
                  type="date"
                  value={quotationDate}
                  onChange={(e) => setQuotationDate(e.target.value)}
                  disabled={saving}
                />
              </div>

              <div className="form-field">
                <label htmlFor="q-delivery">Expected delivery date</label>
                <input
                  id="q-delivery"
                  type="date"
                  value={expectedDeliveryDate}
                  onChange={(e) => setExpectedDeliveryDate(e.target.value)}
                  disabled={saving}
                />
              </div>

              <div className="form-field">
                <label htmlFor="q-transport">Transport charge (leave blank if unknown)</label>
                <input
                  id="q-transport"
                  type="text"
                  inputMode="decimal"
                  value={transportCharge}
                  onChange={(e) => setTransportCharge(e.target.value)}
                  placeholder="e.g. 500.00 or leave blank"
                  disabled={saving}
                />
              </div>

              <div className="form-field">
                <label htmlFor="q-other">Other charges (leave blank if unknown)</label>
                <input
                  id="q-other"
                  type="text"
                  inputMode="decimal"
                  value={otherCharges}
                  onChange={(e) => setOtherCharges(e.target.value)}
                  placeholder="e.g. 0.00 or leave blank"
                  disabled={saving}
                />
              </div>

              <div className="form-field">
                <label htmlFor="q-discount">Discount amount</label>
                <input
                  id="q-discount"
                  type="text"
                  inputMode="decimal"
                  value={discountAmount}
                  onChange={(e) => setDiscountAmount(e.target.value)}
                  placeholder="e.g. 100.00"
                  disabled={saving}
                />
              </div>

              <div className="form-field">
                <label htmlFor="q-notes">Notes</label>
                <input
                  id="q-notes"
                  type="text"
                  value={notes}
                  onChange={(e) => setNotes(e.target.value)}
                  placeholder="Delivery or payment terms..."
                  disabled={saving}
                />
              </div>
            </div>

            <div className="section-gap">
              <div className="card-header">
                <h3>Quotation Items</h3>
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
                        <label htmlFor={`item-prod-${idx}`}>Product *</label>
                        <select
                          id={`item-prod-${idx}`}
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
                        <label htmlFor={`item-qty-${idx}`}>Quantity *</label>
                        <input
                          id={`item-qty-${idx}`}
                          type="text"
                          inputMode="decimal"
                          value={item.quantity}
                          onChange={(e) => updateItemField(idx, "quantity", e.target.value)}
                          placeholder="e.g. 50"
                          disabled={saving}
                        />
                      </div>

                      <div className="form-field">
                        <label htmlFor={`item-unit-${idx}`}>Unit *</label>
                        <select
                          id={`item-unit-${idx}`}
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
                        <label htmlFor={`item-price-${idx}`}>Unit price (₹) *</label>
                        <input
                          id={`item-price-${idx}`}
                          type="text"
                          inputMode="decimal"
                          value={item.unitPrice}
                          onChange={(e) => updateItemField(idx, "unitPrice", e.target.value)}
                          placeholder="e.g. 340.00"
                          disabled={saving}
                        />
                      </div>

                      <div className="form-field">
                        <label htmlFor={`item-notes-${idx}`}>Item notes</label>
                        <input
                          id={`item-notes-${idx}`}
                          type="text"
                          value={item.notes}
                          onChange={(e) => updateItemField(idx, "notes", e.target.value)}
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
              <button type="button" className="btn btn-secondary" onClick={closeForm} disabled={saving}>
                Cancel
              </button>
              <button type="submit" className="btn btn-primary" disabled={saving}>
                {saving
                  ? "Saving..."
                  : editingQuotation
                    ? "Save Draft Changes"
                    : "Save Draft Quotation"}
              </button>
            </div>
          </form>
        </section>
      )}

      {loading ? (
        <div className="card section-gap">
          <LoadingSpinner label="Loading quotations..." />
        </div>
      ) : error ? (
        <div className="section-gap">
          <ErrorMessage
            title="Could not load quotations"
            message={error}
            onRetry={() => void loadData()}
          />
        </div>
      ) : quotations.length === 0 ? (
        <EmptyState
          className="card empty-state section-gap"
          title="No quotations recorded yet"
          description="Create a quotation from a supplier to track prices, charges, and delivery dates."
          action={
            <>
              <Link to="/quotations/voice" className="btn btn-primary">
                Create via Voice
              </Link>
              <button
                type="button"
                className="btn btn-secondary"
                onClick={openCreateForm}
                disabled={suppliers.length === 0 || products.length === 0}
              >
                + New Quotation
              </button>
            </>
          }
        />
      ) : (
        <div className="business-grid section-gap">
          {quotations.map((quotation) => (
            <article key={quotation.id} className="card business-card">
              <div className="business-card-top">
                <div>
                  <h3 className="business-card-title">{quotation.supplierName}</h3>
                  <p className="business-card-type">
                    {quotation.quotationNumber ? `#${quotation.quotationNumber} · ` : ""}
                    {quotation.quotationDate}
                  </p>
                </div>
                <StatusBadge status={quotation.status} />
              </div>

              <dl className="business-meta">
                <div>
                  <dt>Subtotal</dt>
                  <dd className="tabular-nums">{formatInr(quotation.subtotal)}</dd>
                </div>
                <div>
                  <dt>Final Total</dt>
                  <dd className="tabular-nums">
                    {quotation.totalAmountComplete && quotation.totalAmount !== null ? (
                      formatInr(quotation.totalAmount)
                    ) : (
                      <span className="incomplete-tag">Incomplete (unknown charges)</span>
                    )}
                  </dd>
                </div>
                <div>
                  <dt>Expected Delivery</dt>
                  <dd>{quotation.expectedDeliveryDate || "—"}</dd>
                </div>
              </dl>

              <div className="business-card-actions">
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={() => void handleViewDetails(quotation.id)}
                >
                  Details
                </button>
                {quotation.status === "DRAFT" && (
                  <>
                    <button
                      type="button"
                      className="btn btn-secondary btn-sm"
                      onClick={() => openEditForm(quotation)}
                    >
                      Edit
                    </button>
                    <button
                      type="button"
                      className="btn btn-primary btn-sm"
                      onClick={() => setStatusAction({ quotation, type: "confirm" })}
                    >
                      Confirm
                    </button>
                    <button
                      type="button"
                      className="btn btn-danger btn-sm"
                      onClick={() => setStatusAction({ quotation, type: "reject" })}
                    >
                      Reject
                    </button>
                  </>
                )}
              </div>
            </article>
          ))}
        </div>
      )}

      {(detailsLoading || detailsError || selectedDetails) && (
        <section className="card section-gap" aria-label="Quotation details">
          <div className="card-header">
            <h3>Quotation Details</h3>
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
            <LoadingSpinner label="Loading quotation details..." inline />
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
                    <dt>Quotation Date</dt>
                    <dd>{selectedDetails.quotationDate}</dd>
                  </div>
                  <div>
                    <dt>Expected Delivery</dt>
                    <dd>{selectedDetails.expectedDeliveryDate || "—"}</dd>
                  </div>
                  <div>
                    <dt>Subtotal</dt>
                    <dd>{formatInr(selectedDetails.subtotal)}</dd>
                  </div>
                  <div>
                    <dt>Transport Charge</dt>
                    <dd>{formatInr(selectedDetails.transportCharge, "Unknown")}</dd>
                  </div>
                  <div>
                    <dt>Other Charges</dt>
                    <dd>{formatInr(selectedDetails.otherCharges, "Unknown")}</dd>
                  </div>
                  <div>
                    <dt>Discount</dt>
                    <dd>{formatInr(selectedDetails.discountAmount, "None")}</dd>
                  </div>
                  <div>
                    <dt>Total Amount</dt>
                    <dd>
                      {selectedDetails.totalAmountComplete && selectedDetails.totalAmount !== null ? (
                        <strong>{formatInr(selectedDetails.totalAmount)}</strong>
                      ) : (
                        <span className="incomplete-tag">
                          Incomplete total (transport or other charges unknown)
                        </span>
                      )}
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
        open={Boolean(statusAction)}
        title={statusAction?.type === "confirm" ? "Confirm quotation" : "Reject quotation"}
        message={
          statusAction
            ? statusAction.type === "confirm"
              ? `Confirm quotation from "${statusAction.quotation.supplierName}"? Confirmed quotations cannot be edited.`
              : `Reject quotation from "${statusAction.quotation.supplierName}"? Rejected quotations cannot be edited.`
            : ""
        }
        confirmLabel={statusAction?.type === "confirm" ? "Confirm" : "Reject"}
        variant={statusAction?.type === "reject" ? "danger" : "default"}
        loading={updatingStatus}
        onConfirm={() => void handleConfirmStatusChange()}
        onCancel={() => setStatusAction(null)}
      />
    </div>
  );
}
