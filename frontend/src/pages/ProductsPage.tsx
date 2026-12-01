import { useCallback, useEffect, useState, type FormEvent } from "react";
import { Link } from "react-router-dom";
import { parseApiError } from "../api/authApi";
import {
  createProductApi,
  deactivateProductApi,
  listProductsApi,
  searchProductsApi,
  updateProductApi,
} from "../api/productApi";
import { ConfirmDialog } from "../components/ConfirmDialog";
import { ErrorMessage } from "../components/ErrorMessage";
import { LoadingSpinner } from "../components/LoadingSpinner";
import { useBusiness } from "../context/BusinessContext";
import {
  PRODUCT_UNITS,
  PRODUCT_UNIT_LABELS,
  type Product,
  type ProductFormPayload,
  type ProductUnit,
} from "../types/product";

const EMPTY_FORM: ProductFormPayload = {
  productName: "",
  category: "",
  sku: "",
  unit: "BAG",
  description: "",
};

function toFormPayload(product: Product): ProductFormPayload {
  return {
    productName: product.productName,
    category: product.category ?? "",
    sku: product.sku ?? "",
    unit: product.unit,
    description: product.description ?? "",
  };
}

export function ProductsPage() {
  const { activeBusiness } = useBusiness();
  const businessId = activeBusiness?.id;

  const [products, setProducts] = useState<Product[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [searchKeyword, setSearchKeyword] = useState("");
  const [activeSearch, setActiveSearch] = useState<string | null>(null);

  const [formOpen, setFormOpen] = useState(false);
  const [editingProduct, setEditingProduct] = useState<Product | null>(null);
  const [form, setForm] = useState<ProductFormPayload>(EMPTY_FORM);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const [deactivateTarget, setDeactivateTarget] = useState<Product | null>(null);
  const [deactivating, setDeactivating] = useState(false);
  const [statusMessage, setStatusMessage] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const loadProducts = useCallback(async () => {
    if (!businessId) return;
    setLoading(true);
    setError(null);
    try {
      const data = await listProductsApi(businessId);
      setProducts(data);
      setActiveSearch(null);
    } catch (err) {
      setError(parseApiError(err, "Failed to load products.").message);
    } finally {
      setLoading(false);
    }
  }, [businessId]);

  useEffect(() => {
    setFormOpen(false);
    setSearchKeyword("");
    if (businessId) {
      void loadProducts();
    } else {
      setProducts([]);
    }
  }, [businessId, loadProducts]);

  const handleSearch = async (event: FormEvent) => {
    event.preventDefault();
    if (!businessId) return;
    const trimmed = searchKeyword.trim();
    if (!trimmed) {
      await loadProducts();
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const results = await searchProductsApi(businessId, trimmed);
      setProducts(results);
      setActiveSearch(trimmed);
    } catch (err) {
      setError(parseApiError(err, "Search failed.").message);
    } finally {
      setLoading(false);
    }
  };

  const openCreateForm = () => {
    setEditingProduct(null);
    setForm(EMPTY_FORM);
    setFieldErrors({});
    setFormError(null);
    setFormOpen(true);
  };

  const openEditForm = (product: Product) => {
    setEditingProduct(product);
    setForm(toFormPayload(product));
    setFieldErrors({});
    setFormError(null);
    setFormOpen(true);
  };

  const closeForm = () => {
    setFormOpen(false);
    setEditingProduct(null);
    setFieldErrors({});
    setFormError(null);
  };

  const validateForm = (): boolean => {
    const errors: Record<string, string> = {};
    if (!form.productName.trim()) {
      errors.productName = "Product name is required";
    } else if (form.productName.trim().length > 150) {
      errors.productName = "Product name must not exceed 150 characters";
    }
    if (!form.unit) {
      errors.unit = "Unit is required";
    }
    if (form.sku && form.sku.trim().length > 100) {
      errors.sku = "SKU must not exceed 100 characters";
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

    const payload: ProductFormPayload = {
      productName: form.productName.trim(),
      category: form.category?.trim() || undefined,
      sku: form.sku?.trim() || undefined,
      unit: form.unit,
      description: form.description?.trim() || undefined,
    };

    setSaving(true);
    try {
      if (editingProduct) {
        const updated = await updateProductApi(editingProduct.id, businessId, payload);
        setStatusMessage(`Updated product "${updated.productName}".`);
      } else {
        const created = await createProductApi({ ...payload, businessId });
        setStatusMessage(`Added product "${created.productName}".`);
      }
      await loadProducts();
      closeForm();
    } catch (err) {
      const parsed = parseApiError(err, "Unable to save product.");
      setFormError(parsed.message);
      if (parsed.fieldErrors) {
        setFieldErrors(parsed.fieldErrors);
      }
    } finally {
      setSaving(false);
    }
  };

  const handleConfirmDeactivate = async () => {
    if (!businessId || !deactivateTarget) return;
    setDeactivating(true);
    setActionError(null);
    setStatusMessage(null);
    try {
      const updated = await deactivateProductApi(deactivateTarget.id, businessId);
      setStatusMessage(`Deactivated "${updated.productName}".`);
      setDeactivateTarget(null);
      await loadProducts();
    } catch (err) {
      setActionError(parseApiError(err, "Unable to deactivate product.").message);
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
          <p>Select or create a business first to manage its product catalog.</p>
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
          <h2 className="page-heading">Products</h2>
          <p className="page-subheading">
            Product catalog for <strong>{activeBusiness.businessName}</strong>
          </p>
        </div>
        <button type="button" className="btn btn-primary" onClick={openCreateForm}>
          + Add Product
        </button>
      </div>

      <form className="search-bar section-gap" onSubmit={(e) => void handleSearch(e)}>
        <input
          type="search"
          value={searchKeyword}
          onChange={(e) => setSearchKeyword(e.target.value)}
          placeholder="Search by product name or SKU..."
          aria-label="Search products"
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
              void loadProducts();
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
        <section className="card section-gap" aria-label={editingProduct ? "Edit product" : "Add product"}>
          <div className="card-header">
            <h3>{editingProduct ? "Edit Product" : "Add Product"}</h3>
            <button type="button" className="btn btn-secondary btn-sm" onClick={closeForm}>
              Cancel
            </button>
          </div>

          {formError && (
            <div className="section-gap-sm">
              <ErrorMessage title="Could not save product" message={formError} />
            </div>
          )}

          <form className="form-grid" onSubmit={(e) => void handleFormSubmit(e)} noValidate>
            <div className="form-field">
              <label htmlFor="prod-name">Product name *</label>
              <input
                id="prod-name"
                type="text"
                value={form.productName}
                onChange={(e) => setForm({ ...form, productName: e.target.value })}
                placeholder="e.g. OPC Cement 50kg"
                disabled={saving}
              />
              {fieldErrors.productName && (
                <span className="field-error">{fieldErrors.productName}</span>
              )}
            </div>

            <div className="form-field">
              <label htmlFor="prod-unit">Unit *</label>
              <select
                id="prod-unit"
                value={form.unit}
                onChange={(e) => setForm({ ...form, unit: e.target.value as ProductUnit })}
                disabled={saving}
              >
                {PRODUCT_UNITS.map((unit) => (
                  <option key={unit} value={unit}>
                    {PRODUCT_UNIT_LABELS[unit]} ({unit})
                  </option>
                ))}
              </select>
              {fieldErrors.unit && <span className="field-error">{fieldErrors.unit}</span>}
            </div>

            <div className="form-field">
              <label htmlFor="prod-category">Category</label>
              <input
                id="prod-category"
                type="text"
                value={form.category ?? ""}
                onChange={(e) => setForm({ ...form, category: e.target.value })}
                placeholder="e.g. Cement, Steel, Sand"
                disabled={saving}
              />
            </div>

            <div className="form-field">
              <label htmlFor="prod-sku">SKU (optional)</label>
              <input
                id="prod-sku"
                type="text"
                value={form.sku ?? ""}
                onChange={(e) => setForm({ ...form, sku: e.target.value })}
                placeholder="e.g. CEM-OPC-50"
                disabled={saving}
              />
              {fieldErrors.sku && <span className="field-error">{fieldErrors.sku}</span>}
            </div>

            <div className="form-field form-field-full">
              <label htmlFor="prod-desc">Description</label>
              <input
                id="prod-desc"
                type="text"
                value={form.description ?? ""}
                onChange={(e) => setForm({ ...form, description: e.target.value })}
                placeholder="Grade, brand, packaging details..."
                disabled={saving}
              />
            </div>

            <div className="form-actions form-field-full">
              <button type="button" className="btn btn-secondary" onClick={closeForm} disabled={saving}>
                Cancel
              </button>
              <button type="submit" className="btn btn-primary" disabled={saving}>
                {saving ? "Saving..." : editingProduct ? "Save Changes" : "Add Product"}
              </button>
            </div>
          </form>
        </section>
      )}

      {loading ? (
        <div className="card section-gap">
          <LoadingSpinner label="Loading products..." />
        </div>
      ) : error ? (
        <div className="section-gap">
          <ErrorMessage
            title="Could not load products"
            message={error}
            onRetry={() => void loadProducts()}
          />
        </div>
      ) : products.length === 0 ? (
        <div className="card empty-state section-gap">
          <h3>{activeSearch ? `No products match "${activeSearch}"` : "No products yet"}</h3>
          <p>
            {activeSearch
              ? "Try a different product name or SKU."
              : "Add your first product to start recording and comparing quotations."}
          </p>
          {!activeSearch && (
            <button type="button" className="btn btn-primary" onClick={openCreateForm}>
              Add Product
            </button>
          )}
        </div>
      ) : (
        <div className="business-grid section-gap">
          {products.map((product) => (
            <article key={product.id} className="card business-card">
              <div className="business-card-top">
                <div>
                  <h3 className="business-card-title">{product.productName}</h3>
                  <p className="business-card-type">
                    {PRODUCT_UNIT_LABELS[product.unit]} ({product.unit})
                  </p>
                </div>
                <span className={product.active ? "badge badge-up" : "badge badge-down"}>
                  {product.active ? "ACTIVE" : "INACTIVE"}
                </span>
              </div>

              <dl className="business-meta">
                <div>
                  <dt>Category</dt>
                  <dd>{product.category || "—"}</dd>
                </div>
                <div>
                  <dt>SKU</dt>
                  <dd>{product.sku || "—"}</dd>
                </div>
              </dl>

              {product.description && (
                <p className="copy" style={{ fontSize: "0.88rem" }}>
                  {product.description}
                </p>
              )}

              <div className="business-card-actions">
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={() => openEditForm(product)}
                >
                  Edit
                </button>
                {product.active && (
                  <button
                    type="button"
                    className="btn btn-danger btn-sm"
                    onClick={() => setDeactivateTarget(product)}
                  >
                    Deactivate
                  </button>
                )}
              </div>
            </article>
          ))}
        </div>
      )}

      <ConfirmDialog
        open={Boolean(deactivateTarget)}
        title="Deactivate product"
        message={
          deactivateTarget
            ? `Are you sure you want to deactivate "${deactivateTarget.productName}"?`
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
