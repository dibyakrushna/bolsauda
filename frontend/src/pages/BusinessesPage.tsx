import { useState, type FormEvent } from "react";
import { parseApiError } from "../api/authApi";
import {
  createBusinessApi,
  deactivateBusinessApi,
  getBusinessApi,
  updateBusinessApi,
} from "../api/businessApi";
import { ConfirmDialog } from "../components/ConfirmDialog";
import { ErrorMessage } from "../components/ErrorMessage";
import { LoadingSpinner } from "../components/LoadingSpinner";
import { useBusiness } from "../context/BusinessContext";
import type { Business, BusinessFormPayload } from "../types/business";

const EMPTY_FORM: BusinessFormPayload = {
  businessName: "",
  businessType: "",
  phoneNumber: "",
  email: "",
  address: "",
  city: "",
  state: "",
  pincode: "",
};

function toFormPayload(business: Business): BusinessFormPayload {
  return {
    businessName: business.businessName,
    businessType: business.businessType,
    phoneNumber: business.phoneNumber ?? "",
    email: business.email ?? "",
    address: business.address ?? "",
    city: business.city ?? "",
    state: business.state ?? "",
    pincode: business.pincode ?? "",
  };
}

export function BusinessesPage() {
  const { businesses, activeBusiness, loading, error, refreshBusinesses, selectBusiness } =
    useBusiness();

  const [formOpen, setFormOpen] = useState(false);
  const [editingBusiness, setEditingBusiness] = useState<Business | null>(null);
  const [form, setForm] = useState<BusinessFormPayload>(EMPTY_FORM);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const [selectedDetails, setSelectedDetails] = useState<Business | null>(null);
  const [detailsLoading, setDetailsLoading] = useState(false);
  const [detailsError, setDetailsError] = useState<string | null>(null);

  const [deactivateTarget, setDeactivateTarget] = useState<Business | null>(null);
  const [deactivating, setDeactivating] = useState(false);
  const [statusMessage, setStatusMessage] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const openCreateForm = () => {
    setEditingBusiness(null);
    setForm(EMPTY_FORM);
    setFieldErrors({});
    setFormError(null);
    setFormOpen(true);
  };

  const openEditForm = (business: Business) => {
    setEditingBusiness(business);
    setForm(toFormPayload(business));
    setFieldErrors({});
    setFormError(null);
    setFormOpen(true);
  };

  const closeForm = () => {
    setFormOpen(false);
    setEditingBusiness(null);
    setFieldErrors({});
    setFormError(null);
  };

  const validateForm = (): boolean => {
    const errors: Record<string, string> = {};
    if (!form.businessName.trim()) {
      errors.businessName = "Business name is required";
    } else if (form.businessName.trim().length > 150) {
      errors.businessName = "Business name must not exceed 150 characters";
    }
    if (!form.businessType.trim()) {
      errors.businessType = "Business type is required";
    } else if (form.businessType.trim().length > 100) {
      errors.businessType = "Business type must not exceed 100 characters";
    }
    if (form.email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email.trim())) {
      errors.email = "Enter a valid email address";
    }
    setFieldErrors(errors);
    return Object.keys(errors).length === 0;
  };

  const handleFormSubmit = async (event: FormEvent) => {
    event.preventDefault();
    setFormError(null);
    setStatusMessage(null);
    if (!validateForm()) return;

    const payload: BusinessFormPayload = {
      businessName: form.businessName.trim(),
      businessType: form.businessType.trim(),
      phoneNumber: form.phoneNumber?.trim() || undefined,
      email: form.email?.trim() || undefined,
      address: form.address?.trim() || undefined,
      city: form.city?.trim() || undefined,
      state: form.state?.trim() || undefined,
      pincode: form.pincode?.trim() || undefined,
    };

    setSaving(true);
    try {
      if (editingBusiness) {
        const updated = await updateBusinessApi(editingBusiness.id, payload);
        setStatusMessage(`Updated "${updated.businessName}".`);
        if (selectedDetails?.id === updated.id) {
          setSelectedDetails(updated);
        }
      } else {
        const created = await createBusinessApi(payload);
        selectBusiness(created.id);
        setStatusMessage(`Created "${created.businessName}" and set it as active.`);
      }
      await refreshBusinesses();
      closeForm();
    } catch (err) {
      const parsed = parseApiError(err, "Unable to save business.");
      setFormError(parsed.message);
      if (parsed.fieldErrors) {
        setFieldErrors(parsed.fieldErrors);
      }
    } finally {
      setSaving(false);
    }
  };

  const handleViewDetails = async (id: string) => {
    setDetailsLoading(true);
    setDetailsError(null);
    try {
      const details = await getBusinessApi(id);
      setSelectedDetails(details);
    } catch (err) {
      setDetailsError(parseApiError(err, "Unable to load business details.").message);
    } finally {
      setDetailsLoading(false);
    }
  };

  const handleConfirmDeactivate = async () => {
    if (!deactivateTarget) return;
    setDeactivating(true);
    setActionError(null);
    setStatusMessage(null);
    try {
      const updated = await deactivateBusinessApi(deactivateTarget.id);
      setStatusMessage(`Deactivated "${updated.businessName}".`);
      if (selectedDetails?.id === updated.id) {
        setSelectedDetails(updated);
      }
      setDeactivateTarget(null);
      await refreshBusinesses();
    } catch (err) {
      setActionError(parseApiError(err, "Unable to deactivate business.").message);
      setDeactivateTarget(null);
    } finally {
      setDeactivating(false);
    }
  };

  return (
    <div className="page-container">
      <div className="page-header-row">
        <div>
          <h2 className="page-heading">Businesses</h2>
          <p className="page-subheading">
            Manage your hardware and construction-material stores and select your active workspace.
          </p>
        </div>
        <button type="button" className="btn btn-primary" onClick={openCreateForm}>
          + New Business
        </button>
      </div>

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
        <section className="card section-gap" aria-label={editingBusiness ? "Edit business" : "Create business"}>
          <div className="card-header">
            <h3>{editingBusiness ? "Edit Business" : "Create Business"}</h3>
            <button type="button" className="btn btn-secondary btn-sm" onClick={closeForm}>
              Cancel
            </button>
          </div>

          {formError && (
            <div className="section-gap-sm">
              <ErrorMessage title="Could not save business" message={formError} />
            </div>
          )}

          <form className="form-grid" onSubmit={(e) => void handleFormSubmit(e)} noValidate>
            <div className="form-field">
              <label htmlFor="biz-name">Business name *</label>
              <input
                id="biz-name"
                type="text"
                value={form.businessName}
                onChange={(e) => setForm({ ...form, businessName: e.target.value })}
                placeholder="e.g. Asha Hardware & Cement"
                disabled={saving}
              />
              {fieldErrors.businessName && (
                <span className="field-error">{fieldErrors.businessName}</span>
              )}
            </div>

            <div className="form-field">
              <label htmlFor="biz-type">Business type *</label>
              <input
                id="biz-type"
                type="text"
                value={form.businessType}
                onChange={(e) => setForm({ ...form, businessType: e.target.value })}
                placeholder="e.g. Hardware & Construction Materials"
                disabled={saving}
              />
              {fieldErrors.businessType && (
                <span className="field-error">{fieldErrors.businessType}</span>
              )}
            </div>

            <div className="form-field">
              <label htmlFor="biz-phone">Phone number</label>
              <input
                id="biz-phone"
                type="tel"
                value={form.phoneNumber ?? ""}
                onChange={(e) => setForm({ ...form, phoneNumber: e.target.value })}
                placeholder="+91 98765 43210"
                disabled={saving}
              />
              {fieldErrors.phoneNumber && (
                <span className="field-error">{fieldErrors.phoneNumber}</span>
              )}
            </div>

            <div className="form-field">
              <label htmlFor="biz-email">Email</label>
              <input
                id="biz-email"
                type="email"
                value={form.email ?? ""}
                onChange={(e) => setForm({ ...form, email: e.target.value })}
                placeholder="contact@store.in"
                disabled={saving}
              />
              {fieldErrors.email && <span className="field-error">{fieldErrors.email}</span>}
            </div>

            <div className="form-field form-field-full">
              <label htmlFor="biz-address">Address</label>
              <input
                id="biz-address"
                type="text"
                value={form.address ?? ""}
                onChange={(e) => setForm({ ...form, address: e.target.value })}
                placeholder="Street, area, landmark"
                disabled={saving}
              />
            </div>

            <div className="form-field">
              <label htmlFor="biz-city">City</label>
              <input
                id="biz-city"
                type="text"
                value={form.city ?? ""}
                onChange={(e) => setForm({ ...form, city: e.target.value })}
                disabled={saving}
              />
            </div>

            <div className="form-field">
              <label htmlFor="biz-state">State</label>
              <input
                id="biz-state"
                type="text"
                value={form.state ?? ""}
                onChange={(e) => setForm({ ...form, state: e.target.value })}
                disabled={saving}
              />
            </div>

            <div className="form-field">
              <label htmlFor="biz-pincode">Pincode</label>
              <input
                id="biz-pincode"
                type="text"
                value={form.pincode ?? ""}
                onChange={(e) => setForm({ ...form, pincode: e.target.value })}
                disabled={saving}
              />
            </div>

            <div className="form-actions form-field-full">
              <button type="button" className="btn btn-secondary" onClick={closeForm} disabled={saving}>
                Cancel
              </button>
              <button type="submit" className="btn btn-primary" disabled={saving}>
                {saving ? "Saving..." : editingBusiness ? "Save Changes" : "Create Business"}
              </button>
            </div>
          </form>
        </section>
      )}

      {loading ? (
        <div className="card section-gap">
          <LoadingSpinner label="Loading your businesses..." />
        </div>
      ) : error ? (
        <div className="section-gap">
          <ErrorMessage
            title="Could not load businesses"
            message={error}
            onRetry={() => void refreshBusinesses()}
          />
        </div>
      ) : businesses.length === 0 ? (
        <div className="card empty-state section-gap">
          <h3>No businesses yet</h3>
          <p>Create your first store or business to start managing suppliers and quotations.</p>
          <button type="button" className="btn btn-primary" onClick={openCreateForm}>
            Create your first business
          </button>
        </div>
      ) : (
        <div className="business-grid section-gap">
          {businesses.map((business) => {
            const isSelected = activeBusiness?.id === business.id;
            return (
              <article
                key={business.id}
                className={isSelected ? "card business-card business-card-selected" : "card business-card"}
              >
                <div className="business-card-top">
                  <div>
                    <h3 className="business-card-title">{business.businessName}</h3>
                    <p className="business-card-type">{business.businessType}</p>
                  </div>
                  <div className="pill-group">
                    {isSelected && <span className="badge badge-up">Active Workspace</span>}
                    <span className={business.active ? "badge badge-up" : "badge badge-down"}>
                      {business.active ? "ACTIVE" : "INACTIVE"}
                    </span>
                  </div>
                </div>

                <dl className="business-meta">
                  <div>
                    <dt>Location</dt>
                    <dd>{[business.city, business.state].filter(Boolean).join(", ") || "—"}</dd>
                  </div>
                  <div>
                    <dt>Phone</dt>
                    <dd>{business.phoneNumber || "—"}</dd>
                  </div>
                </dl>

                <div className="business-card-actions">
                  {business.active && !isSelected && (
                    <button
                      type="button"
                      className="btn btn-primary btn-sm"
                      onClick={() => {
                        selectBusiness(business.id);
                        setStatusMessage(`Selected "${business.businessName}" as active workspace.`);
                      }}
                    >
                      Set Active
                    </button>
                  )}
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    onClick={() => void handleViewDetails(business.id)}
                  >
                    Details
                  </button>
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    onClick={() => openEditForm(business)}
                  >
                    Edit
                  </button>
                  {business.active && (
                    <button
                      type="button"
                      className="btn btn-danger btn-sm"
                      onClick={() => setDeactivateTarget(business)}
                    >
                      Deactivate
                    </button>
                  )}
                </div>
              </article>
            );
          })}
        </div>
      )}

      {(detailsLoading || detailsError || selectedDetails) && (
        <section className="card section-gap" aria-label="Business details">
          <div className="card-header">
            <h3>Business Details</h3>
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
            <LoadingSpinner label="Loading business details..." inline />
          ) : detailsError ? (
            <ErrorMessage title="Could not load details" message={detailsError} />
          ) : (
            selectedDetails && (
              <dl className="details-grid">
                <div>
                  <dt>Business Name</dt>
                  <dd>{selectedDetails.businessName}</dd>
                </div>
                <div>
                  <dt>Business Type</dt>
                  <dd>{selectedDetails.businessType}</dd>
                </div>
                <div>
                  <dt>Owner</dt>
                  <dd>{selectedDetails.ownerName}</dd>
                </div>
                <div>
                  <dt>Status</dt>
                  <dd>{selectedDetails.active ? "Active" : "Inactive"}</dd>
                </div>
                <div>
                  <dt>Phone</dt>
                  <dd>{selectedDetails.phoneNumber || "—"}</dd>
                </div>
                <div>
                  <dt>Email</dt>
                  <dd>{selectedDetails.email || "—"}</dd>
                </div>
                <div>
                  <dt>Address</dt>
                  <dd>{selectedDetails.address || "—"}</dd>
                </div>
                <div>
                  <dt>City / State / Pincode</dt>
                  <dd>
                    {[selectedDetails.city, selectedDetails.state, selectedDetails.pincode]
                      .filter(Boolean)
                      .join(", ") || "—"}
                  </dd>
                </div>
              </dl>
            )
          )}
        </section>
      )}

      <ConfirmDialog
        open={Boolean(deactivateTarget)}
        title="Deactivate business"
        message={
          deactivateTarget
            ? `Are you sure you want to deactivate "${deactivateTarget.businessName}"? Inactive businesses cannot create new suppliers, products, or quotations.`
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
