import { useCallback, useEffect, useState, type FormEvent } from "react";
import { Link } from "react-router-dom";
import { parseApiError } from "../api/authApi";
import {
  createSupplierApi,
  deactivateSupplierApi,
  getSupplierApi,
  listSuppliersApi,
  searchSuppliersApi,
  updateSupplierApi,
} from "../api/supplierApi";
import { ConfirmDialog } from "../components/ConfirmDialog";
import { ErrorMessage } from "../components/ErrorMessage";
import { LoadingSpinner } from "../components/LoadingSpinner";
import { useBusiness } from "../context/BusinessContext";
import type { Supplier, SupplierFormPayload } from "../types/supplier";

const EMPTY_FORM: SupplierFormPayload = {
  supplierName: "",
  contactPerson: "",
  phoneNumber: "",
  alternatePhone: "",
  email: "",
  address: "",
  city: "",
  state: "",
  notes: "",
};

function toFormPayload(supplier: Supplier): SupplierFormPayload {
  return {
    supplierName: supplier.supplierName,
    contactPerson: supplier.contactPerson ?? "",
    phoneNumber: supplier.phoneNumber,
    alternatePhone: supplier.alternatePhone ?? "",
    email: supplier.email ?? "",
    address: supplier.address ?? "",
    city: supplier.city ?? "",
    state: supplier.state ?? "",
    notes: supplier.notes ?? "",
  };
}

export function SuppliersPage() {
  const { activeBusiness } = useBusiness();
  const businessId = activeBusiness?.id;

  const [suppliers, setSuppliers] = useState<Supplier[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [searchKeyword, setSearchKeyword] = useState("");
  const [activeSearch, setActiveSearch] = useState<string | null>(null);

  const [formOpen, setFormOpen] = useState(false);
  const [editingSupplier, setEditingSupplier] = useState<Supplier | null>(null);
  const [form, setForm] = useState<SupplierFormPayload>(EMPTY_FORM);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const [selectedDetails, setSelectedDetails] = useState<Supplier | null>(null);
  const [detailsLoading, setDetailsLoading] = useState(false);
  const [detailsError, setDetailsError] = useState<string | null>(null);

  const [deactivateTarget, setDeactivateTarget] = useState<Supplier | null>(null);
  const [deactivating, setDeactivating] = useState(false);
  const [statusMessage, setStatusMessage] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const loadSuppliers = useCallback(async () => {
    if (!businessId) return;
    setLoading(true);
    setError(null);
    try {
      const data = await listSuppliersApi(businessId);
      setSuppliers(data);
      setActiveSearch(null);
    } catch (err) {
      setError(parseApiError(err, "Failed to load suppliers.").message);
    } finally {
      setLoading(false);
    }
  }, [businessId]);

  useEffect(() => {
    setSelectedDetails(null);
    setFormOpen(false);
    setSearchKeyword("");
    if (businessId) {
      void loadSuppliers();
    } else {
      setSuppliers([]);
    }
  }, [businessId, loadSuppliers]);

  const handleSearch = async (event: FormEvent) => {
    event.preventDefault();
    if (!businessId) return;
    const trimmed = searchKeyword.trim();
    if (!trimmed) {
      await loadSuppliers();
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const results = await searchSuppliersApi(businessId, trimmed);
      setSuppliers(results);
      setActiveSearch(trimmed);
    } catch (err) {
      setError(parseApiError(err, "Search failed.").message);
    } finally {
      setLoading(false);
    }
  };

  const openCreateForm = () => {
    setEditingSupplier(null);
    setForm(EMPTY_FORM);
    setFieldErrors({});
    setFormError(null);
    setFormOpen(true);
  };

  const openEditForm = (supplier: Supplier) => {
    setEditingSupplier(supplier);
    setForm(toFormPayload(supplier));
    setFieldErrors({});
    setFormError(null);
    setFormOpen(true);
  };

  const closeForm = () => {
    setFormOpen(false);
    setEditingSupplier(null);
    setFieldErrors({});
    setFormError(null);
  };

  const validateForm = (): boolean => {
    const errors: Record<string, string> = {};
    if (!form.supplierName.trim()) {
      errors.supplierName = "Supplier name is required";
    } else if (form.supplierName.trim().length > 150) {
      errors.supplierName = "Supplier name must not exceed 150 characters";
    }
    if (!form.phoneNumber.trim()) {
      errors.phoneNumber = "Phone number is required";
    } else if (form.phoneNumber.trim().length > 20) {
      errors.phoneNumber = "Phone number must not exceed 20 characters";
    }
    if (form.email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email.trim())) {
      errors.email = "Enter a valid email address";
    }
    setFieldErrors(errors);
    return Object.keys(errors).length === 0;
  };

  const handleFormSubmit = async (event: FormEvent) => {
    event.preventDefault();
    if (!businessId) return;
    setFormError(null);
    setStatusMessage(null);
    if (!validateForm()) return;

    const payload: SupplierFormPayload = {
      supplierName: form.supplierName.trim(),
      contactPerson: form.contactPerson?.trim() || undefined,
      phoneNumber: form.phoneNumber.trim(),
      alternatePhone: form.alternatePhone?.trim() || undefined,
      email: form.email?.trim() || undefined,
      address: form.address?.trim() || undefined,
      city: form.city?.trim() || undefined,
      state: form.state?.trim() || undefined,
      notes: form.notes?.trim() || undefined,
    };

    setSaving(true);
    try {
      if (editingSupplier) {
        const updated = await updateSupplierApi(editingSupplier.id, businessId, payload);
        setStatusMessage(`Updated supplier "${updated.supplierName}".`);
        if (selectedDetails?.id === updated.id) {
          setSelectedDetails(updated);
        }
      } else {
        const created = await createSupplierApi({ ...payload, businessId });
        setStatusMessage(`Added supplier "${created.supplierName}".`);
      }
      await loadSuppliers();
      closeForm();
    } catch (err) {
      const parsed = parseApiError(err, "Unable to save supplier.");
      setFormError(parsed.message);
      if (parsed.fieldErrors) {
        setFieldErrors(parsed.fieldErrors);
      }
    } finally {
      setSaving(false);
    }
  };

  const handleViewDetails = async (id: string) => {
    if (!businessId) return;
    setDetailsLoading(true);
    setDetailsError(null);
    try {
      const details = await getSupplierApi(id, businessId);
      setSelectedDetails(details);
    } catch (err) {
      setDetailsError(parseApiError(err, "Unable to load supplier details.").message);
    } finally {
      setDetailsLoading(false);
    }
  };

  const handleConfirmDeactivate = async () => {
    if (!businessId || !deactivateTarget) return;
    setDeactivating(true);
    setActionError(null);
    setStatusMessage(null);
    try {
      const updated = await deactivateSupplierApi(deactivateTarget.id, businessId);
      setStatusMessage(`Deactivated "${updated.supplierName}".`);
      if (selectedDetails?.id === updated.id) {
        setSelectedDetails(updated);
      }
      setDeactivateTarget(null);
      await loadSuppliers();
    } catch (err) {
      setActionError(parseApiError(err, "Unable to deactivate supplier.").message);
      setDeactivateTarget(null);
    } finally {
      setDeactivating(false);
    }
  };

  if (!activeBusiness) {
    return (
      <div className="page-container">
        <div className="card empty-state">
          <h3>No active business selected</h3>
          <p>Select or create a business first to manage its suppliers.</p>
          <Link to="/businesses" className="btn btn-primary" style={{ textDecoration: "none" }}>
            Go to Businesses
          </Link>
        </div>
      </div>
    );
  }

  return (
    <div className="page-container">
      <div className="page-header-row">
        <div>
          <h2 className="page-heading">Suppliers</h2>
          <p className="page-subheading">
            Suppliers for <strong>{activeBusiness.businessName}</strong>
          </p>
        </div>
        <button type="button" className="btn btn-primary" onClick={openCreateForm}>
          + Add Supplier
        </button>
      </div>

      <form className="search-bar section-gap" onSubmit={(e) => void handleSearch(e)}>
        <input
          type="search"
          value={searchKeyword}
          onChange={(e) => setSearchKeyword(e.target.value)}
          placeholder="Search by supplier name or phone number..."
          aria-label="Search suppliers"
        />
        <button type="submit" className="btn btn-secondary" disabled={loading}>
          Search
        </button>
        {activeSearch !== null && (
          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => {
              setSearchKeyword("");
              void loadSuppliers();
            }}
          >
            Clear
          </button>
        )}
      </form>

      {statusMessage && (
        <div className="success-banner" role="status">
          <span>{statusMessage}</span>
          <button
            type="button"
            className="banner-dismiss"
            onClick={() => setStatusMessage(null)}
            aria-label="Dismiss message"
          >
            ✕
          </button>
        </div>
      )}

      {actionError && (
        <div className="section-gap">
          <ErrorMessage title="Action failed" message={actionError} />
        </div>
      )}

      {formOpen && (
        <section className="card section-gap" aria-label={editingSupplier ? "Edit supplier" : "Add supplier"}>
          <div className="card-header">
            <h3>{editingSupplier ? "Edit Supplier" : "Add Supplier"}</h3>
            <button type="button" className="btn btn-secondary btn-sm" onClick={closeForm}>
              Cancel
            </button>
          </div>

          {formError && (
            <div className="section-gap-sm">
              <ErrorMessage title="Could not save supplier" message={formError} />
            </div>
          )}

          <form className="form-grid" onSubmit={(e) => void handleFormSubmit(e)} noValidate>
            <div className="form-field">
              <label htmlFor="sup-name">Supplier name *</label>
              <input
                id="sup-name"
                type="text"
                value={form.supplierName}
                onChange={(e) => setForm({ ...form, supplierName: e.target.value })}
                placeholder="e.g. Sharma Traders"
                disabled={saving}
              />
              {fieldErrors.supplierName && (
                <span className="field-error">{fieldErrors.supplierName}</span>
              )}
            </div>

            <div className="form-field">
              <label htmlFor="sup-phone">Phone number *</label>
              <input
                id="sup-phone"
                type="tel"
                value={form.phoneNumber}
                onChange={(e) => setForm({ ...form, phoneNumber: e.target.value })}
                placeholder="+91 98765 43210"
                disabled={saving}
              />
              {fieldErrors.phoneNumber && (
                <span className="field-error">{fieldErrors.phoneNumber}</span>
              )}
            </div>

            <div className="form-field">
              <label htmlFor="sup-contact">Contact person</label>
              <input
                id="sup-contact"
                type="text"
                value={form.contactPerson ?? ""}
                onChange={(e) => setForm({ ...form, contactPerson: e.target.value })}
                disabled={saving}
              />
            </div>

            <div className="form-field">
              <label htmlFor="sup-alt-phone">Alternate phone</label>
              <input
                id="sup-alt-phone"
                type="tel"
                value={form.alternatePhone ?? ""}
                onChange={(e) => setForm({ ...form, alternatePhone: e.target.value })}
                disabled={saving}
              />
            </div>

            <div className="form-field">
              <label htmlFor="sup-email">Email</label>
              <input
                id="sup-email"
                type="email"
                value={form.email ?? ""}
                onChange={(e) => setForm({ ...form, email: e.target.value })}
                disabled={saving}
              />
              {fieldErrors.email && <span className="field-error">{fieldErrors.email}</span>}
            </div>

            <div className="form-field">
              <label htmlFor="sup-city">City</label>
              <input
                id="sup-city"
                type="text"
                value={form.city ?? ""}
                onChange={(e) => setForm({ ...form, city: e.target.value })}
                disabled={saving}
              />
            </div>

            <div className="form-field">
              <label htmlFor="sup-state">State</label>
              <input
                id="sup-state"
                type="text"
                value={form.state ?? ""}
                onChange={(e) => setForm({ ...form, state: e.target.value })}
                disabled={saving}
              />
            </div>

            <div className="form-field">
              <label htmlFor="sup-address">Address</label>
              <input
                id="sup-address"
                type="text"
                value={form.address ?? ""}
                onChange={(e) => setForm({ ...form, address: e.target.value })}
                disabled={saving}
              />
            </div>

            <div className="form-field form-field-full">
              <label htmlFor="sup-notes">Notes</label>
              <input
                id="sup-notes"
                type="text"
                value={form.notes ?? ""}
                onChange={(e) => setForm({ ...form, notes: e.target.value })}
                placeholder="Payment terms, delivery notes..."
                disabled={saving}
              />
            </div>

            <div className="form-actions form-field-full">
              <button type="button" className="btn btn-secondary" onClick={closeForm} disabled={saving}>
                Cancel
              </button>
              <button type="submit" className="btn btn-primary" disabled={saving}>
                {saving ? "Saving..." : editingSupplier ? "Save Changes" : "Add Supplier"}
              </button>
            </div>
          </form>
        </section>
      )}

      {loading ? (
        <div className="card section-gap">
          <LoadingSpinner label="Loading suppliers..." />
        </div>
      ) : error ? (
        <div className="section-gap">
          <ErrorMessage
            title="Could not load suppliers"
            message={error}
            onRetry={() => void loadSuppliers()}
          />
        </div>
      ) : suppliers.length === 0 ? (
        <div className="card empty-state section-gap">
          <h3>{activeSearch ? `No suppliers match "${activeSearch}"` : "No suppliers yet"}</h3>
          <p>
            {activeSearch
              ? "Try a different supplier name or phone number."
              : "Add your first supplier to start recording quotations."}
          </p>
          {!activeSearch && (
            <button type="button" className="btn btn-primary" onClick={openCreateForm}>
              Add Supplier
            </button>
          )}
        </div>
      ) : (
        <div className="business-grid section-gap">
          {suppliers.map((supplier) => (
            <article key={supplier.id} className="card business-card">
              <div className="business-card-top">
                <div>
                  <h3 className="business-card-title">{supplier.supplierName}</h3>
                  <p className="business-card-type">{supplier.phoneNumber}</p>
                </div>
                <span className={supplier.active ? "badge badge-up" : "badge badge-down"}>
                  {supplier.active ? "ACTIVE" : "INACTIVE"}
                </span>
              </div>

              <dl className="business-meta">
                <div>
                  <dt>Contact</dt>
                  <dd>{supplier.contactPerson || "—"}</dd>
                </div>
                <div>
                  <dt>Location</dt>
                  <dd>{[supplier.city, supplier.state].filter(Boolean).join(", ") || "—"}</dd>
                </div>
              </dl>

              <div className="business-card-actions">
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={() => void handleViewDetails(supplier.id)}
                >
                  Details
                </button>
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={() => openEditForm(supplier)}
                >
                  Edit
                </button>
                {supplier.active && (
                  <button
                    type="button"
                    className="btn btn-danger btn-sm"
                    onClick={() => setDeactivateTarget(supplier)}
                  >
                    Deactivate
                  </button>
                )}
              </div>
            </article>
          ))}
        </div>
      )}

      {(detailsLoading || detailsError || selectedDetails) && (
        <section className="card section-gap" aria-label="Supplier details">
          <div className="card-header">
            <h3>Supplier Details</h3>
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
            <LoadingSpinner label="Loading supplier details..." inline />
          ) : detailsError ? (
            <ErrorMessage title="Could not load details" message={detailsError} />
          ) : (
            selectedDetails && (
              <dl className="details-grid">
                <div>
                  <dt>Supplier Name</dt>
                  <dd>{selectedDetails.supplierName}</dd>
                </div>
                <div>
                  <dt>Phone</dt>
                  <dd>{selectedDetails.phoneNumber}</dd>
                </div>
                <div>
                  <dt>Contact Person</dt>
                  <dd>{selectedDetails.contactPerson || "—"}</dd>
                </div>
                <div>
                  <dt>Alternate Phone</dt>
                  <dd>{selectedDetails.alternatePhone || "—"}</dd>
                </div>
                <div>
                  <dt>Email</dt>
                  <dd>{selectedDetails.email || "—"}</dd>
                </div>
                <div>
                  <dt>Status</dt>
                  <dd>{selectedDetails.active ? "Active" : "Inactive"}</dd>
                </div>
                <div>
                  <dt>Address</dt>
                  <dd>{selectedDetails.address || "—"}</dd>
                </div>
                <div>
                  <dt>City / State</dt>
                  <dd>{[selectedDetails.city, selectedDetails.state].filter(Boolean).join(", ") || "—"}</dd>
                </div>
                <div>
                  <dt>Notes</dt>
                  <dd>{selectedDetails.notes || "—"}</dd>
                </div>
              </dl>
            )
          )}
        </section>
      )}

      <ConfirmDialog
        open={Boolean(deactivateTarget)}
        title="Deactivate supplier"
        message={
          deactivateTarget
            ? `Are you sure you want to deactivate "${deactivateTarget.supplierName}"?`
            : ""
        }
        confirmLabel="Deactivate"
        variant="danger"
        loading={deactivating}
        onConfirm={() => void handleConfirmDeactivate()}
        onCancel={() => setDeactivateTarget(null)}
      />
    </div>
  );
}
