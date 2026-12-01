import { useCallback, useEffect, useRef, useState, type FormEvent } from "react";
import { useNavigate } from "react-router-dom";
import { approveAndCreateQuotationApi, checkQuotationRecordsApi } from "../../api/aiApi";
import { parseApiError } from "../../api/authApi";
import { listProductsApi } from "../../api/productApi";
import { listSuppliersApi } from "../../api/supplierApi";
import { useBusiness } from "../../context/BusinessContext";
import type {
  AiExtractedQuotationResponse,
  AiRecordCheckResponse,
  AiRecordEntityCheck,
  AiRecordStatus,
} from "../../types/ai";
import { PRODUCT_UNITS, type Product } from "../../types/product";
import type { Supplier } from "../../types/supplier";
import {
  buildDraftFromExtraction,
  buildRecordCheckRequest,
  createEmptyDraft,
  createEmptyItemDraft,
  getTodayIsoDate,
  rematchDraftToCatalog,
  validateApprovalDraft,
  type VoiceQuotationDraft,
  type VoiceQuotationItemDraft,
} from "../../utils/voiceQuotationDraft";
import type { AiApproveCreateRequest } from "../../types/ai";
import { ConfirmDialog } from "../ConfirmDialog";
import { ErrorMessage } from "../ErrorMessage";
import { LoadingSpinner } from "../LoadingSpinner";

interface VoiceQuotationEditorProps {
  extraction: AiExtractedQuotationResponse | null;
  extracting?: boolean;
}

function MissingBadge({ value, label = "Not provided" }: { value: string | undefined; label?: string }) {
  if (value && value.trim() !== "") {
    return null;
  }
  return <span className="missing-field-pill">{label}</span>;
}

function RecordStatusPill({ status }: { status?: AiRecordStatus }) {
  if (!status) {
    return <span className="badge badge-loading">Checking...</span>;
  }
  if (status === "EXISTING") {
    return <span className="badge badge-up">Existing — will be reused</span>;
  }
  if (status === "NEW") {
    return <span className="badge record-status-new">New — will be created after approval</span>;
  }
  if (status === "POSSIBLE_DUPLICATE") {
    return <span className="badge record-status-dup">Possible duplicate — requires confirmation</span>;
  }
  return <span className="missing-field-pill">Missing information — fill details</span>;
}

function EntityCheckAlert({
  check,
  onSelectCandidate,
  allowOverride,
  onToggleOverride,
}: {
  check?: AiRecordEntityCheck;
  onSelectCandidate?: (id: string) => void;
  allowOverride?: boolean;
  onToggleOverride?: (next: boolean) => void;
}) {
  if (!check) {
    return null;
  }
  if (check.status === "EXISTING" || check.status === "NEW") {
    return <p className="field-hint" style={{ margin: "0.35rem 0 0" }}>{check.reason}</p>;
  }

  return (
    <div className="inline-check-alert" role="status">
      <p className="field-error" style={{ margin: 0 }}>{check.reason}</p>
      {check.missingFields.length > 0 && (
        <p className="field-hint" style={{ margin: "0.25rem 0 0" }}>
          Missing: {check.missingFields.join(", ")}
        </p>
      )}
      {check.candidates.length > 0 && onSelectCandidate && (
        <div className="candidate-chips">
          {check.candidates.map((cand) => (
            <button
              key={cand.id}
              type="button"
              className="btn btn-secondary btn-sm"
              onClick={() => onSelectCandidate(cand.id)}
            >
              Use &ldquo;{cand.name}&rdquo; ({Math.round(cand.score * 100)}%)
            </button>
          ))}
        </div>
      )}
      {check.status === "POSSIBLE_DUPLICATE" && onToggleOverride && (
        <label className="override-checkbox-row">
          <input
            type="checkbox"
            checked={Boolean(allowOverride)}
            onChange={(e) => onToggleOverride(e.target.checked)}
          />
          <span>I confirm this is a distinct new record (not a duplicate)</span>
        </label>
      )}
    </div>
  );
}

export function VoiceQuotationEditor({
  extraction,
  extracting = false,
}: VoiceQuotationEditorProps) {
  const navigate = useNavigate();
  const {
    businesses,
    activeBusiness,
    loading: businessesLoading,
    error: businessesError,
    refreshBusinesses,
    selectBusiness,
  } = useBusiness();
  const businessId = activeBusiness?.id;

  const [suppliers, setSuppliers] = useState<Supplier[]>([]);
  const [products, setProducts] = useState<Product[]>([]);
  const [catalogLoading, setCatalogLoading] = useState(false);
  const [catalogError, setCatalogError] = useState<string | null>(null);
  const [manualPreviewOpen, setManualPreviewOpen] = useState(false);

  const [draft, setDraft] = useState<VoiceQuotationDraft>(() =>
    extraction ? buildDraftFromExtraction(extraction, [], []) : createEmptyDraft(),
  );
  const [checkResult, setCheckResult] = useState<AiRecordCheckResponse | null>(null);
  const [checkingRecords, setCheckingRecords] = useState(false);
  const [checkError, setCheckError] = useState<string | null>(null);

  const [validationError, setValidationError] = useState<string | null>(null);
  const [saveError, setSaveError] = useState<string | null>(null);
  const [saveSuccess, setSaveSuccess] = useState<string | null>(null);
  const [pendingApproval, setPendingApproval] = useState<AiApproveCreateRequest | null>(null);
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [saving, setSaving] = useState(false);

  const saveInFlightRef = useRef(false);
  const lastExtractionRef = useRef<AiExtractedQuotationResponse | null | undefined>(undefined);

  const loadCatalog = useCallback(
    async (targetBusinessId: string | undefined, extractionChanged: boolean) => {
      if (!targetBusinessId) {
        setSuppliers([]);
        setProducts([]);
        if (extractionChanged) {
          setDraft(
            extraction ? buildDraftFromExtraction(extraction, [], []) : createEmptyDraft(),
          );
        }
        return;
      }

      setCatalogLoading(true);
      setCatalogError(null);
      try {
        const [supplierList, productList] = await Promise.all([
          listSuppliersApi(targetBusinessId),
          listProductsApi(targetBusinessId),
        ]);
        const activeSuppliers = supplierList.filter((s) => s.active);
        const activeProducts = productList.filter((p) => p.active);
        setSuppliers(activeSuppliers);
        setProducts(activeProducts);

        setDraft((prev) => {
          if (extractionChanged) {
            return extraction
              ? buildDraftFromExtraction(extraction, activeSuppliers, activeProducts)
              : createEmptyDraft(activeProducts[0]?.unit ?? "BAG");
          }
          return rematchDraftToCatalog(prev, activeSuppliers, activeProducts);
        });

        setValidationError(null);
        setSaveError(null);
        setPendingApproval(null);
        setConfirmOpen(false);
      } catch (err) {
        setCatalogError(
          parseApiError(err, "Failed to load suppliers and products for the selected business.")
            .message,
        );
      } finally {
        setCatalogLoading(false);
      }
    },
    [extraction],
  );

  useEffect(() => {
    const extractionChanged = lastExtractionRef.current !== extraction;
    lastExtractionRef.current = extraction;
    setSaveSuccess(null);
    void loadCatalog(businessId, extractionChanged);
  }, [businessId, extraction, loadCatalog]);

  const showPreviewForm = Boolean(extraction) || manualPreviewOpen;

  const runRecordCheck = useCallback(async () => {
    if (!showPreviewForm) {
      return;
    }
    setCheckingRecords(true);
    setCheckError(null);
    try {
      const response = await checkQuotationRecordsApi(
        buildRecordCheckRequest(businessId, draft),
      );
      setCheckResult(response);
    } catch (err) {
      setCheckError(parseApiError(err, "Unable to check existing business records.").message);
    } finally {
      setCheckingRecords(false);
    }
  }, [businessId, draft, showPreviewForm]);

  useEffect(() => {
    if (!showPreviewForm || catalogLoading) {
      return;
    }
    const timer = window.setTimeout(() => {
      void runRecordCheck();
    }, 250);
    return () => window.clearTimeout(timer);
  }, [showPreviewForm, catalogLoading, runRecordCheck]);

  const clearFeedback = () => {
    setValidationError(null);
    setSaveError(null);
    setSaveSuccess(null);
  };

  const updateHeaderField = <K extends keyof VoiceQuotationDraft>(
    field: K,
    value: VoiceQuotationDraft[K],
  ) => {
    setDraft((prev) => ({ ...prev, [field]: value }));
    clearFeedback();
  };

  const handleBusinessSelect = (nextBusinessId: string) => {
    selectBusiness(nextBusinessId);
    setDraft((prev) => ({
      ...prev,
      buyerBusinessMode: "existing",
      buyerBusinessConfirmedCreate: false,
    }));
    clearFeedback();
  };

  const handleSupplierSelect = (nextSupplierId: string) => {
    const supplier = suppliers.find((s) => s.id === nextSupplierId);
    setDraft((prev) => ({
      ...prev,
      supplierId: nextSupplierId,
      supplierAllowDuplicateOverride: false,
      supplierName: supplier ? supplier.supplierName : prev.supplierName,
      supplierPhone: supplier ? supplier.phoneNumber : prev.supplierPhone,
      proprietorName: supplier?.contactPerson || prev.proprietorName,
      enterpriseName: supplier ? supplier.supplierName : prev.enterpriseName,
    }));
    clearFeedback();
  };

  const handleProductChange = (index: number, nextProductId: string) => {
    const product = products.find((p) => p.id === nextProductId);
    setDraft((prev) => ({
      ...prev,
      items: prev.items.map((row, idx) =>
        idx === index
          ? {
              ...row,
              productId: nextProductId,
              allowDuplicateOverride: false,
              productName: product ? product.productName : row.productName,
              category: product?.category ?? row.category,
              sku: product?.sku ?? row.sku,
              unit: product ? product.unit : row.unit,
            }
          : row,
      ),
    }));
    clearFeedback();
  };

  const updateItemField = <K extends keyof VoiceQuotationItemDraft>(
    index: number,
    field: K,
    value: VoiceQuotationItemDraft[K],
  ) => {
    setDraft((prev) => ({
      ...prev,
      items: prev.items.map((row, idx) => (idx === index ? { ...row, [field]: value } : row)),
    }));
    clearFeedback();
  };

  const addItemRow = () => {
    setDraft((prev) => ({
      ...prev,
      items: [...prev.items, createEmptyItemDraft(products[0]?.unit ?? "BAG")],
    }));
    clearFeedback();
  };

  const removeItemRow = (index: number) => {
    setDraft((prev) => ({
      ...prev,
      items: prev.items.length <= 1 ? prev.items : prev.items.filter((_, idx) => idx !== index),
    }));
    clearFeedback();
  };

  const handleRequestApproval = (event: FormEvent) => {
    event.preventDefault();
    if (saving || saveInFlightRef.current) {
      return;
    }

    const validation = validateApprovalDraft(businessId, draft, checkResult);
    if (!validation.valid) {
      setValidationError(validation.error);
      setSaveError(null);
      return;
    }

    setValidationError(null);
    setSaveError(null);
    setPendingApproval(validation.request);
    setConfirmOpen(true);
  };

  const handleConfirmedApproveCreate = async () => {
    if (!pendingApproval || saving || saveInFlightRef.current) {
      return;
    }

    saveInFlightRef.current = true;
    setSaving(true);
    setSaveError(null);

    try {
      const result = await approveAndCreateQuotationApi(pendingApproval);
      if (result.businessCreated) {
        await refreshBusinesses();
      }
      selectBusiness(result.businessId);

      const parts: string[] = [];
      if (result.businessCreated) parts.push(`business "${result.businessName}"`);
      if (result.supplierCreated) parts.push(`supplier "${result.supplierName}"`);
      if (result.createdProductIds.length > 0) {
        parts.push(`${result.createdProductIds.length} new product(s)`);
      }
      const createdSummary =
        parts.length > 0 ? `Created ${parts.join(", ")} and ` : "";
      const successMsg = `${createdSummary}Saved quotation for "${result.supplierName}" with backend-calculated totals.`;

      setConfirmOpen(false);
      setPendingApproval(null);
      setSaveSuccess(successMsg);

      navigate(`/quotations?quotationId=${encodeURIComponent(result.quotation.id)}`, {
        state: {
          savedQuotation: result.quotation,
          statusMessage: successMsg,
        },
      });
    } catch (err) {
      setConfirmOpen(false);
      setSaveError(
        parseApiError(
          err,
          "Approval transaction failed and rolled back cleanly. Review fields and retry.",
        ).message,
      );
      void runRecordCheck();
    } finally {
      saveInFlightRef.current = false;
      setSaving(false);
    }
  };

  const activeBusinesses = businesses.filter((b) => b.active);
  const selectableBusinesses = activeBusinesses.length > 0 ? activeBusinesses : businesses;
  const todayIso = getTodayIsoDate();
  const creatingBusiness = draft.buyerBusinessMode === "create";
  const newProductCount = draft.items.filter(
    (item) => creatingBusiness || !item.productId,
  ).length;
  const reusedProductCount = draft.items.length - newProductCount;

  return (
    <section className="card section-gap preview-section-card" aria-label="Quotation preview">
      <div className="card-header">
        <div>
          <p className="eyebrow">Approval-Based Quotation Review</p>
          <h3 style={{ marginTop: "0.25rem" }}>Review Extracted Details, Verify Records &amp; Approve</h3>
        </div>
        <div className="inline-actions">
          {activeBusiness && !creatingBusiness && (
            <span className="env-pill">Buyer: {activeBusiness.businessName}</span>
          )}
          {showPreviewForm && (
            <button
              type="button"
              className="btn btn-secondary btn-sm"
              onClick={() => void runRecordCheck()}
              disabled={checkingRecords || saving}
            >
              {checkingRecords ? "Checking Records..." : "Re-check Existing Records"}
            </button>
          )}
        </div>
      </div>

      {extracting ? (
        <LoadingSpinner label="Extracting structured quotation details..." />
      ) : !showPreviewForm ? (
        <div className="preview-empty-state">
          <p className="copy">
            No quotation extracted yet. Record a voice note, type or paste supplier text, or upload
            an audio file above to review and approve record creation.
          </p>
          <button
            type="button"
            className="btn btn-secondary"
            style={{ marginTop: "0.9rem" }}
            onClick={() => setManualPreviewOpen(true)}
          >
            Start Blank Preview Manually
          </button>
        </div>
      ) : (
        <form onSubmit={handleRequestApproval} className="auth-form" noValidate>
          {checkError && <ErrorMessage title="Record check warning" message={checkError} />}
          {checkResult && checkResult.warnings.length > 0 && (
            <div className="wispr-warning-list" role="status">
              <strong>Record Check Notices</strong>
              <ul>
                {checkResult.warnings.map((w, i) => (
                  <li key={`${w}-${i}`}>{w}</li>
                ))}
              </ul>
            </div>
          )}

          {/* 1. Buyer Business Check */}
          <div className="preview-group">
            <div className="inline-match-header">
              <h4 className="preview-group-title">1. Buyer Business (Your Store / Firm)</h4>
              <div className="inline-actions">
                <RecordStatusPill status={checkResult?.businessCheck.status} />
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={() =>
                    updateHeaderField(
                      "buyerBusinessMode",
                      creatingBusiness ? "existing" : "create",
                    )
                  }
                  disabled={saving}
                >
                  {creatingBusiness ? "Select Existing Business" : "+ New Buyer Business"}
                </button>
              </div>
            </div>

            {businessesLoading ? (
              <LoadingSpinner label="Loading your businesses..." />
            ) : businessesError ? (
              <ErrorMessage
                title="Could not load businesses"
                message={businessesError}
                onRetry={() => void refreshBusinesses()}
              />
            ) : !creatingBusiness ? (
              <div className="form-field">
                <label htmlFor="voice-edit-business">
                  Existing Buyer Business *{" "}
                  <MissingBadge value={businessId} label="Selection required" />
                </label>
                <select
                  id="voice-edit-business"
                  value={businessId ?? ""}
                  onChange={(e) => handleBusinessSelect(e.target.value)}
                  disabled={saving || catalogLoading}
                >
                  <option value="">Select your buyer business...</option>
                  {selectableBusinesses.map((biz) => (
                    <option key={biz.id} value={biz.id}>
                      {biz.businessName} ({biz.businessType})
                    </option>
                  ))}
                </select>
                {selectableBusinesses.length === 0 && (
                  <span className="field-hint">
                    No buyer business exists yet — click <strong>+ New Buyer Business</strong> to
                    create one after confirmation.
                  </span>
                )}
              </div>
            ) : (
              <div className="inline-create-panel">
                <h5>Create New Buyer Business (Upon Explicit Approval)</h5>
                <div className="form-grid">
                  <div className="form-field">
                    <label htmlFor="buyer-biz-name">Buyer Business Name *</label>
                    <input
                      id="buyer-biz-name"
                      type="text"
                      value={draft.buyerBusinessName ?? ""}
                      onChange={(e) => updateHeaderField("buyerBusinessName", e.target.value)}
                      placeholder="Your hardware shop / firm name"
                      disabled={saving}
                    />
                  </div>
                  <div className="form-field">
                    <label htmlFor="buyer-biz-type">Business Type *</label>
                    <input
                      id="buyer-biz-type"
                      type="text"
                      value={draft.buyerBusinessType ?? ""}
                      onChange={(e) => updateHeaderField("buyerBusinessType", e.target.value)}
                      placeholder="Hardware & Construction Materials"
                      disabled={saving}
                    />
                  </div>
                </div>
                <label className="override-checkbox-row" style={{ marginTop: "0.65rem" }}>
                  <input
                    id="buyer-business-confirm"
                    type="checkbox"
                    checked={Boolean(draft.buyerBusinessConfirmedCreate)}
                    onChange={(e) =>
                      updateHeaderField("buyerBusinessConfirmedCreate", e.target.checked)
                    }
                    disabled={saving}
                  />
                  <span>
                    I explicitly confirm <strong>{draft.buyerBusinessName || "this"}</strong> is my
                    buyer business (not the supplier&apos;s enterprise name).
                  </span>
                </label>
              </div>
            )}

            <EntityCheckAlert
              check={checkResult?.businessCheck}
              onSelectCandidate={(id) => handleBusinessSelect(id)}
            />
          </div>

          {catalogLoading ? (
            <LoadingSpinner label="Loading suppliers and product catalog..." />
          ) : catalogError ? (
            <ErrorMessage
              title="Could not load business records"
              message={catalogError}
              onRetry={() => void loadCatalog(businessId, false)}
            />
          ) : (
            <>
              {/* 2. Supplier Check & Party Details */}
              <div className="preview-group">
                <div className="inline-match-header">
                  <h4 className="preview-group-title">2. Supplier Matching &amp; Details</h4>
                  <RecordStatusPill status={checkResult?.supplierCheck.status} />
                </div>

                <div className="form-grid">
                  {!creatingBusiness && (
                    <div className="form-field form-field-full">
                      <label htmlFor="voice-edit-supplier">
                        Reuse Existing Supplier (Optional if Creating New)
                        {draft.extractedSupplierName && (
                          <span className="voice-match-hint">
                            {" "}
                            (AI heard: &ldquo;{draft.extractedSupplierName}&rdquo;)
                          </span>
                        )}
                      </label>
                      <select
                        id="voice-edit-supplier"
                        value={draft.supplierId}
                        onChange={(e) => handleSupplierSelect(e.target.value)}
                        disabled={saving}
                      >
                        <option value="">
                          Create new supplier after approval (using details below)...
                        </option>
                        {suppliers.map((supplier) => (
                          <option key={supplier.id} value={supplier.id}>
                            {supplier.supplierName} ({supplier.phoneNumber})
                          </option>
                        ))}
                      </select>
                    </div>
                  )}

                  <div className="form-field">
                    <label htmlFor="voice-edit-supplier-name">
                      Supplier Name * <MissingBadge value={draft.supplierName} />
                    </label>
                    <input
                      id="voice-edit-supplier-name"
                      type="text"
                      value={draft.supplierName ?? ""}
                      onChange={(e) => updateHeaderField("supplierName", e.target.value)}
                      disabled={saving || Boolean(draft.supplierId && !creatingBusiness)}
                      placeholder="Not provided"
                    />
                  </div>

                  <div className="form-field">
                    <label htmlFor="voice-edit-supplier-phone">
                      Supplier Phone Number {!draft.supplierId || creatingBusiness ? "*" : ""}{" "}
                      <MissingBadge value={draft.supplierPhone} label="Required if new" />
                    </label>
                    <input
                      id="voice-edit-supplier-phone"
                      type="text"
                      value={draft.supplierPhone ?? ""}
                      onChange={(e) => updateHeaderField("supplierPhone", e.target.value)}
                      disabled={saving || Boolean(draft.supplierId && !creatingBusiness)}
                      placeholder="Enter real 10-digit phone (never invented)"
                    />
                  </div>

                  <div className="form-field">
                    <label htmlFor="voice-edit-proprietor">
                      Proprietor / Contact Person <MissingBadge value={draft.proprietorName} />
                    </label>
                    <input
                      id="voice-edit-proprietor"
                      type="text"
                      value={draft.proprietorName ?? ""}
                      onChange={(e) => updateHeaderField("proprietorName", e.target.value)}
                      disabled={saving}
                      placeholder="Not provided"
                    />
                  </div>

                  <div className="form-field">
                    <label htmlFor="voice-edit-enterprise">
                      Supplier Enterprise Name <MissingBadge value={draft.enterpriseName} />
                    </label>
                    <input
                      id="voice-edit-enterprise"
                      type="text"
                      value={draft.enterpriseName ?? ""}
                      onChange={(e) => updateHeaderField("enterpriseName", e.target.value)}
                      disabled={saving}
                      placeholder="Supplier's company name (separate from buyer)"
                    />
                  </div>
                </div>

                <EntityCheckAlert
                  check={checkResult?.supplierCheck}
                  onSelectCandidate={(id) => handleSupplierSelect(id)}
                  allowOverride={draft.supplierAllowDuplicateOverride}
                  onToggleOverride={(next) =>
                    updateHeaderField("supplierAllowDuplicateOverride", next)
                  }
                />
              </div>

              {/* 3. Dates, Charges & Payment Terms */}
              <div className="preview-group">
                <h4 className="preview-group-title">3. Quotation Dates, Charges &amp; Payment Terms</h4>
                <div className="form-grid">
                  <div className="form-field">
                    <label htmlFor="voice-edit-qnum">
                      Quotation Number (Optional) <MissingBadge value={draft.quotationNumber} />
                    </label>
                    <input
                      id="voice-edit-qnum"
                      type="text"
                      maxLength={50}
                      value={draft.quotationNumber}
                      onChange={(e) => updateHeaderField("quotationNumber", e.target.value)}
                      disabled={saving}
                      placeholder="Optional"
                    />
                  </div>

                  <div className="form-field">
                    <label htmlFor="voice-edit-qdate">
                      Quotation Date (Optional){" "}
                      <MissingBadge value={draft.quotationDate} label="Uses today on save" />
                    </label>
                    <input
                      id="voice-edit-qdate"
                      type="date"
                      value={draft.quotationDate}
                      onChange={(e) => updateHeaderField("quotationDate", e.target.value)}
                      disabled={saving}
                    />
                    <span className="field-hint">
                      Optional — defaults to {todayIso} upon approval if omitted.
                    </span>
                  </div>

                  <div className="form-field">
                    <label htmlFor="voice-edit-ddate">
                      Expected Delivery Date <MissingBadge value={draft.expectedDeliveryDate} />
                    </label>
                    <input
                      id="voice-edit-ddate"
                      type="date"
                      value={draft.expectedDeliveryDate}
                      onChange={(e) => updateHeaderField("expectedDeliveryDate", e.target.value)}
                      disabled={saving}
                    />
                  </div>

                  <div className="form-field">
                    <label htmlFor="voice-edit-payment-terms">
                      Payment Terms <MissingBadge value={draft.paymentTerms} />
                    </label>
                    <input
                      id="voice-edit-payment-terms"
                      type="text"
                      value={draft.paymentTerms ?? ""}
                      onChange={(e) => updateHeaderField("paymentTerms", e.target.value)}
                      disabled={saving}
                      placeholder="Not provided (e.g. Full payment after delivery)"
                    />
                  </div>

                  <div className="form-field">
                    <label htmlFor="voice-edit-validity">
                      Quotation Validity <MissingBadge value={draft.validityText} />
                    </label>
                    <input
                      id="voice-edit-validity"
                      type="text"
                      maxLength={150}
                      value={draft.validityText ?? ""}
                      onChange={(e) => updateHeaderField("validityText", e.target.value)}
                      disabled={saving}
                      placeholder="Not provided (e.g. 7 days)"
                    />
                  </div>

                  <div className="form-field">
                    <label htmlFor="voice-edit-transport">
                      Transport Charge (₹) <MissingBadge value={draft.transportCharge} />
                    </label>
                    <input
                      id="voice-edit-transport"
                      type="number"
                      step="0.01"
                      min="0"
                      value={draft.transportCharge}
                      onChange={(e) => updateHeaderField("transportCharge", e.target.value)}
                      disabled={saving}
                      placeholder="Unknown (remains null, not 0)"
                    />
                  </div>

                  <div className="form-field">
                    <label htmlFor="voice-edit-loading-charge">
                      Loading Charge (₹) <MissingBadge value={draft.loadingCharge} />
                    </label>
                    <input
                      id="voice-edit-loading-charge"
                      type="number"
                      step="0.01"
                      min="0"
                      value={draft.loadingCharge ?? ""}
                      onChange={(e) => updateHeaderField("loadingCharge", e.target.value)}
                      disabled={saving}
                      placeholder="Unknown (remains null, not 0)"
                    />
                  </div>

                  <div className="form-field">
                    <label htmlFor="voice-edit-unloading-charge">
                      Unloading Charge (₹) <MissingBadge value={draft.unloadingCharge} />
                    </label>
                    <input
                      id="voice-edit-unloading-charge"
                      type="number"
                      step="0.01"
                      min="0"
                      value={draft.unloadingCharge ?? ""}
                      onChange={(e) => updateHeaderField("unloadingCharge", e.target.value)}
                      disabled={saving}
                      placeholder="Unknown (remains null, not 0)"
                    />
                  </div>

                  <div className="form-field">
                    <label htmlFor="voice-edit-other-charges">
                      Other Additional Charges (₹) <MissingBadge value={draft.otherCharges} />
                    </label>
                    <input
                      id="voice-edit-other-charges"
                      type="number"
                      step="0.01"
                      min="0"
                      value={draft.otherCharges}
                      onChange={(e) => updateHeaderField("otherCharges", e.target.value)}
                      disabled={saving}
                      placeholder="Unknown (remains null, not 0)"
                    />
                  </div>

                  <div className="form-field">
                    <label htmlFor="voice-edit-discount">
                      Discount (₹) <MissingBadge value={draft.discountAmount} />
                    </label>
                    <input
                      id="voice-edit-discount"
                      type="number"
                      step="0.01"
                      min="0"
                      value={draft.discountAmount}
                      onChange={(e) => updateHeaderField("discountAmount", e.target.value)}
                      disabled={saving}
                      placeholder="Unknown (remains null, not 0)"
                    />
                  </div>

                  <div className="form-field">
                    <label htmlFor="voice-edit-gst-percent">
                      GST (%) <MissingBadge value={draft.gstPercent} />
                    </label>
                    <input
                      id="voice-edit-gst-percent"
                      type="number"
                      step="0.01"
                      min="0"
                      max="100"
                      value={draft.gstPercent ?? ""}
                      onChange={(e) => updateHeaderField("gstPercent", e.target.value)}
                      disabled={saving}
                      placeholder="e.g. 18 for 18%"
                    />
                  </div>

                  <div className="form-field">
                    <label htmlFor="voice-edit-tax">
                      Tax / GST Amount (₹) <MissingBadge value={draft.taxAmount} />
                    </label>
                    <input
                      id="voice-edit-tax"
                      type="number"
                      step="0.01"
                      min="0"
                      value={draft.taxAmount ?? ""}
                      onChange={(e) => updateHeaderField("taxAmount", e.target.value)}
                      disabled={saving}
                      placeholder="Unknown (not 0)"
                    />
                  </div>

                  <div className="form-field form-field-full">
                    <label htmlFor="voice-edit-notes">
                      Notes <MissingBadge value={draft.notes} />
                    </label>
                    <input
                      id="voice-edit-notes"
                      type="text"
                      maxLength={1000}
                      value={draft.notes}
                      onChange={(e) => updateHeaderField("notes", e.target.value)}
                      disabled={saving}
                      placeholder="Not provided"
                    />
                  </div>
                </div>
              </div>

              {/* 4. Product Rows & Automatic Matching */}
              <div className="card-header" style={{ marginTop: "0.75rem", marginBottom: "0.25rem" }}>
                <h4 style={{ margin: 0 }}>4. Products &amp; Specifications ({draft.items.length}) *</h4>
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={addItemRow}
                  disabled={saving}
                >
                  + Add Product Row
                </button>
              </div>

              <div className="items-stack">
                {draft.items.map((item, idx) => {
                  const itemCheck = checkResult?.items.find((entry) => entry.index === idx)?.productCheck;
                  return (
                    <div key={idx} className="item-row-card">
                      <div className="inline-match-header" style={{ marginBottom: "0.65rem" }}>
                        <strong>
                          Item {idx + 1}
                          {item.extractedProductName && (
                            <span className="voice-match-hint">
                              {" "}
                              (AI heard: &ldquo;{item.extractedProductName}&rdquo;)
                            </span>
                          )}
                        </strong>
                        <RecordStatusPill status={itemCheck?.status} />
                      </div>

                      <div className="form-grid">
                        {!creatingBusiness && (
                          <div className="form-field form-field-full">
                            <label htmlFor={`voice-item-product-${idx}`}>
                              Reuse Existing Catalog Product (or leave unselected to create new)
                            </label>
                            <select
                              id={`voice-item-product-${idx}`}
                              value={item.productId}
                              onChange={(e) => handleProductChange(idx, e.target.value)}
                              disabled={saving}
                            >
                              <option value="">
                                Create new product &ldquo;{item.productName || "Unnamed"}&rdquo; after approval
                              </option>
                              {products.map((product) => (
                                <option key={product.id} value={product.id}>
                                  {product.productName} ({product.unit})
                                  {product.sku ? ` [${product.sku}]` : ""}
                                </option>
                              ))}
                            </select>
                          </div>
                        )}

                        <div className="form-field">
                          <label htmlFor={`voice-item-pname-${idx}`}>
                            Product Name * <MissingBadge value={item.productName} />
                          </label>
                          <input
                            id={`voice-item-pname-${idx}`}
                            type="text"
                            value={item.productName ?? ""}
                            onChange={(e) => updateItemField(idx, "productName", e.target.value)}
                            disabled={saving || Boolean(item.productId && !creatingBusiness)}
                            placeholder="Not provided"
                          />
                        </div>

                        <div className="form-field">
                          <label htmlFor={`voice-item-category-${idx}`}>Category</label>
                          <input
                            id={`voice-item-category-${idx}`}
                            type="text"
                            value={item.category ?? ""}
                            onChange={(e) => updateItemField(idx, "category", e.target.value)}
                            disabled={saving || Boolean(item.productId && !creatingBusiness)}
                            placeholder="e.g. Cement, Steel, Sand"
                          />
                        </div>

                        <div className="form-field">
                          <label htmlFor={`voice-item-sku-${idx}`}>SKU</label>
                          <input
                            id={`voice-item-sku-${idx}`}
                            type="text"
                            value={item.sku ?? ""}
                            onChange={(e) => updateItemField(idx, "sku", e.target.value)}
                            disabled={saving || Boolean(item.productId && !creatingBusiness)}
                            placeholder="Optional unique code"
                          />
                        </div>

                        <div className="form-field">
                          <label htmlFor={`voice-item-brand-${idx}`}>
                            Brand <MissingBadge value={item.brand} />
                          </label>
                          <input
                            id={`voice-item-brand-${idx}`}
                            type="text"
                            value={item.brand ?? ""}
                            onChange={(e) => updateItemField(idx, "brand", e.target.value)}
                            disabled={saving}
                            placeholder="Not provided"
                          />
                        </div>

                        <div className="form-field">
                          <label htmlFor={`voice-item-quality-${idx}`}>
                            Quality / Grade / Specification{" "}
                            <MissingBadge value={item.qualitySpecification} />
                          </label>
                          <input
                            id={`voice-item-quality-${idx}`}
                            type="text"
                            value={item.qualitySpecification ?? ""}
                            onChange={(e) =>
                              updateItemField(idx, "qualitySpecification", e.target.value)
                            }
                            disabled={saving}
                            placeholder="Preserved on quotation item"
                          />
                        </div>

                        <div className="form-field">
                          <label htmlFor={`voice-item-qty-${idx}`}>
                            Quantity * <MissingBadge value={item.quantity} />
                          </label>
                          <input
                            id={`voice-item-qty-${idx}`}
                            type="number"
                            step="0.0001"
                            min="0.0001"
                            value={item.quantity}
                            onChange={(e) => updateItemField(idx, "quantity", e.target.value)}
                            disabled={saving}
                            placeholder="Not provided"
                          />
                        </div>

                        <div className="form-field">
                          <label htmlFor={`voice-item-unit-${idx}`}>Unit *</label>
                          <select
                            id={`voice-item-unit-${idx}`}
                            value={item.unit}
                            onChange={(e) =>
                              updateItemField(idx, "unit", e.target.value as Product["unit"])
                            }
                            disabled={saving}
                          >
                            {PRODUCT_UNITS.map((unit) => (
                              <option key={unit} value={unit}>
                                {unit}
                              </option>
                            ))}
                          </select>
                        </div>

                        <div className="form-field">
                          <label htmlFor={`voice-item-price-${idx}`}>
                            Unit Price (₹) * <MissingBadge value={item.unitPrice} />
                          </label>
                          <input
                            id={`voice-item-price-${idx}`}
                            type="number"
                            step="0.01"
                            min="0"
                            value={item.unitPrice}
                            onChange={(e) => updateItemField(idx, "unitPrice", e.target.value)}
                            disabled={saving}
                            placeholder="Unknown"
                          />
                        </div>

                        <div className="form-field">
                          <label htmlFor={`voice-item-notes-${idx}`}>Item Notes</label>
                          <input
                            id={`voice-item-notes-${idx}`}
                            type="text"
                            maxLength={500}
                            value={item.notes}
                            onChange={(e) => updateItemField(idx, "notes", e.target.value)}
                            disabled={saving}
                            placeholder="Optional"
                          />
                        </div>
                      </div>

                      <EntityCheckAlert
                        check={itemCheck}
                        onSelectCandidate={(id) => handleProductChange(idx, id)}
                        allowOverride={item.allowDuplicateOverride}
                        onToggleOverride={(next) =>
                          updateItemField(idx, "allowDuplicateOverride", next)
                        }
                      />

                      {draft.items.length > 1 && (
                        <div className="form-actions" style={{ marginTop: "0.6rem" }}>
                          <button
                            type="button"
                            className="btn btn-secondary btn-sm"
                            onClick={() => removeItemRow(idx)}
                            disabled={saving}
                          >
                            Remove Row
                          </button>
                        </div>
                      )}
                    </div>
                  );
                })}
              </div>

              {validationError && <ErrorMessage title="Validation error" message={validationError} />}
              {saveError && <ErrorMessage title="Approval failed" message={saveError} />}
              {saveSuccess && (
                <div className="success-banner" role="status">
                  <span>{saveSuccess}</span>
                </div>
              )}

              <p className="hint" style={{ margin: 0 }}>
                Nothing is saved until you approve. New records and the quotation execute in one
                atomic database transaction — if quotation saving fails, no partial records are
                left behind.
              </p>

              <div className="form-actions">
                <button
                  type="submit"
                  className="btn btn-primary voice-save-btn"
                  disabled={saving}
                >
                  {saving ? "Creating Approved Records..." : "Approve & Create Records"}
                </button>
              </div>
            </>
          )}
        </form>
      )}

      <ConfirmDialog
        open={confirmOpen}
        title="Approve & Create Records"
        message={
          `Proceed with atomic approval? Buyer Business: ${
            creatingBusiness
              ? `Create "${draft.buyerBusinessName}"`
              : `Reuse "${activeBusiness?.businessName ?? ""}"`
          } | Supplier: ${
            !creatingBusiness && draft.supplierId
              ? `Reuse "${draft.supplierName}"`
              : `Create "${draft.supplierName}" (${draft.supplierPhone})`
          } | Products: Reuse ${reusedProductCount}, Create ${newProductCount} new | Quotation Date: ${
            draft.quotationDate.trim() || `${todayIso} (fallback)`
          }.`
        }
        confirmLabel="Approve & Create Records"
        loading={saving}
        onConfirm={() => void handleConfirmedApproveCreate()}
        onCancel={() => {
          if (!saving) {
            setConfirmOpen(false);
          }
        }}
      />
    </section>
  );
}
