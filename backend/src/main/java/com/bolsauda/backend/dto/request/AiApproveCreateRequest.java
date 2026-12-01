package com.bolsauda.backend.dto.request;

import com.bolsauda.backend.entity.enums.ProductUnit;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * User-approved request to reuse existing records or atomically create missing buyer business,
 * supplier, product, and quotation records in a single database transaction.
 */
public class AiApproveCreateRequest {

    @NotNull(message = "Explicit user approval is required")
    @AssertTrue(message = "Records and quotation must be explicitly approved before creation")
    private Boolean approved;

    @NotNull(message = "Buyer business selection or creation details are required")
    @Valid
    private BuyerBusinessApproval business;

    @NotNull(message = "Supplier selection or creation details are required")
    @Valid
    private SupplierApproval supplier;

    @Size(max = 50, message = "Quotation number must not exceed 50 characters")
    private String quotationNumber;

    private LocalDate quotationDate;

    private LocalDate expectedDeliveryDate;

    @DecimalMin(value = "0.00", message = "Transport charge must not be negative")
    private BigDecimal transportCharge;

    @DecimalMin(value = "0.00", message = "Loading charge must not be negative")
    private BigDecimal loadingCharge;

    @DecimalMin(value = "0.00", message = "Unloading charge must not be negative")
    private BigDecimal unloadingCharge;

    @DecimalMin(value = "0.00", message = "Loading/unloading charge must not be negative")
    private BigDecimal loadingUnloadingCharge;

    @DecimalMin(value = "0.00", message = "Other charges must not be negative")
    private BigDecimal otherCharges;

    @DecimalMin(value = "0.00", message = "Discount amount must not be negative")
    private BigDecimal discountAmount;

    @DecimalMin(value = "0.00", message = "GST percentage must not be negative")
    @DecimalMax(value = "100.00", message = "GST percentage must not exceed 100")
    private BigDecimal gstPercent;

    @DecimalMin(value = "0.00", message = "Tax amount must not be negative")
    private BigDecimal taxAmount;

    @Size(max = 200, message = "Payment terms must not exceed 200 characters")
    private String paymentTerms;

    @Size(max = 150, message = "Validity must not exceed 150 characters")
    private String validityText;

    @Size(max = 1000, message = "Notes must not exceed 1000 characters")
    private String notes;

    @NotEmpty(message = "At least one quotation item is required")
    @Valid
    private List<ApproveCreateItemRequest> items;

    public AiApproveCreateRequest() {
    }

    public Boolean getApproved() {
        return approved;
    }

    public void setApproved(Boolean approved) {
        this.approved = approved;
    }

    public BuyerBusinessApproval getBusiness() {
        return business;
    }

    public void setBusiness(BuyerBusinessApproval business) {
        this.business = business;
    }

    public SupplierApproval getSupplier() {
        return supplier;
    }

    public void setSupplier(SupplierApproval supplier) {
        this.supplier = supplier;
    }

    public String getQuotationNumber() {
        return quotationNumber;
    }

    public void setQuotationNumber(String quotationNumber) {
        this.quotationNumber = quotationNumber;
    }

    public LocalDate getQuotationDate() {
        return quotationDate;
    }

    public void setQuotationDate(LocalDate quotationDate) {
        this.quotationDate = quotationDate;
    }

    public LocalDate getExpectedDeliveryDate() {
        return expectedDeliveryDate;
    }

    public void setExpectedDeliveryDate(LocalDate expectedDeliveryDate) {
        this.expectedDeliveryDate = expectedDeliveryDate;
    }

    public BigDecimal getTransportCharge() {
        return transportCharge;
    }

    public void setTransportCharge(BigDecimal transportCharge) {
        this.transportCharge = transportCharge;
    }

    public BigDecimal getLoadingCharge() {
        return loadingCharge;
    }

    public void setLoadingCharge(BigDecimal loadingCharge) {
        this.loadingCharge = loadingCharge;
    }

    public BigDecimal getUnloadingCharge() {
        return unloadingCharge;
    }

    public void setUnloadingCharge(BigDecimal unloadingCharge) {
        this.unloadingCharge = unloadingCharge;
    }

    public BigDecimal getLoadingUnloadingCharge() {
        return loadingUnloadingCharge;
    }

    public void setLoadingUnloadingCharge(BigDecimal loadingUnloadingCharge) {
        this.loadingUnloadingCharge = loadingUnloadingCharge;
    }

    public BigDecimal getOtherCharges() {
        return otherCharges;
    }

    public void setOtherCharges(BigDecimal otherCharges) {
        this.otherCharges = otherCharges;
    }

    public BigDecimal getDiscountAmount() {
        return discountAmount;
    }

    public void setDiscountAmount(BigDecimal discountAmount) {
        this.discountAmount = discountAmount;
    }

    public BigDecimal getGstPercent() {
        return gstPercent;
    }

    public void setGstPercent(BigDecimal gstPercent) {
        this.gstPercent = gstPercent;
    }

    public BigDecimal getTaxAmount() {
        return taxAmount;
    }

    public void setTaxAmount(BigDecimal taxAmount) {
        this.taxAmount = taxAmount;
    }

    public String getPaymentTerms() {
        return paymentTerms;
    }

    public void setPaymentTerms(String paymentTerms) {
        this.paymentTerms = paymentTerms;
    }

    public String getValidityText() {
        return validityText;
    }

    public void setValidityText(String validityText) {
        this.validityText = validityText;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public List<ApproveCreateItemRequest> getItems() {
        return items;
    }

    public void setItems(List<ApproveCreateItemRequest> items) {
        this.items = items;
    }

    public static class BuyerBusinessApproval {

        @NotNull(message = "Business action is required")
        private AiRecordAction action;

        private UUID existingBusinessId;
        private Boolean confirmedCreate;
        private String businessName;
        private String businessType;
        private String phoneNumber;
        private String city;
        private String state;

        public BuyerBusinessApproval() {
        }

        public AiRecordAction getAction() {
            return action;
        }

        public void setAction(AiRecordAction action) {
            this.action = action;
        }

        public UUID getExistingBusinessId() {
            return existingBusinessId;
        }

        public void setExistingBusinessId(UUID existingBusinessId) {
            this.existingBusinessId = existingBusinessId;
        }

        public Boolean getConfirmedCreate() {
            return confirmedCreate;
        }

        public void setConfirmedCreate(Boolean confirmedCreate) {
            this.confirmedCreate = confirmedCreate;
        }

        public String getBusinessName() {
            return businessName;
        }

        public void setBusinessName(String businessName) {
            this.businessName = businessName;
        }

        public String getBusinessType() {
            return businessType;
        }

        public void setBusinessType(String businessType) {
            this.businessType = businessType;
        }

        public String getPhoneNumber() {
            return phoneNumber;
        }

        public void setPhoneNumber(String phoneNumber) {
            this.phoneNumber = phoneNumber;
        }

        public String getCity() {
            return city;
        }

        public void setCity(String city) {
            this.city = city;
        }

        public String getState() {
            return state;
        }

        public void setState(String state) {
            this.state = state;
        }
    }

    public static class SupplierApproval {

        @NotNull(message = "Supplier action is required")
        private AiRecordAction action;

        private UUID existingSupplierId;
        private boolean allowDuplicateOverride;
        private String supplierName;
        private String proprietorName;
        private String enterpriseName;
        private String phoneNumber;
        private String city;
        private String notes;

        public SupplierApproval() {
        }

        public AiRecordAction getAction() {
            return action;
        }

        public void setAction(AiRecordAction action) {
            this.action = action;
        }

        public UUID getExistingSupplierId() {
            return existingSupplierId;
        }

        public void setExistingSupplierId(UUID existingSupplierId) {
            this.existingSupplierId = existingSupplierId;
        }

        public boolean isAllowDuplicateOverride() {
            return allowDuplicateOverride;
        }

        public void setAllowDuplicateOverride(boolean allowDuplicateOverride) {
            this.allowDuplicateOverride = allowDuplicateOverride;
        }

        public String getSupplierName() {
            return supplierName;
        }

        public void setSupplierName(String supplierName) {
            this.supplierName = supplierName;
        }

        public String getProprietorName() {
            return proprietorName;
        }

        public void setProprietorName(String proprietorName) {
            this.proprietorName = proprietorName;
        }

        public String getEnterpriseName() {
            return enterpriseName;
        }

        public void setEnterpriseName(String enterpriseName) {
            this.enterpriseName = enterpriseName;
        }

        public String getPhoneNumber() {
            return phoneNumber;
        }

        public void setPhoneNumber(String phoneNumber) {
            this.phoneNumber = phoneNumber;
        }

        public String getCity() {
            return city;
        }

        public void setCity(String city) {
            this.city = city;
        }

        public String getNotes() {
            return notes;
        }

        public void setNotes(String notes) {
            this.notes = notes;
        }
    }

    public static class ApproveCreateItemRequest {

        @NotNull(message = "Item action is required")
        private AiRecordAction action;

        private UUID existingProductId;
        private boolean allowDuplicateOverride;
        private String productName;
        private String category;
        private String sku;
        private String brand;
        private String qualitySpecification;

        @NotNull(message = "Quantity is required")
        @DecimalMin(value = "0.0001", message = "Quantity must be greater than zero")
        private BigDecimal quantity;

        @NotNull(message = "Unit is required")
        private ProductUnit unit;

        @NotNull(message = "Unit price is required")
        @DecimalMin(value = "0.00", message = "Unit price must not be negative")
        private BigDecimal unitPrice;

        @Size(max = 500, message = "Item notes must not exceed 500 characters")
        private String notes;

        public ApproveCreateItemRequest() {
        }

        public AiRecordAction getAction() {
            return action;
        }

        public void setAction(AiRecordAction action) {
            this.action = action;
        }

        public UUID getExistingProductId() {
            return existingProductId;
        }

        public void setExistingProductId(UUID existingProductId) {
            this.existingProductId = existingProductId;
        }

        public boolean isAllowDuplicateOverride() {
            return allowDuplicateOverride;
        }

        public void setAllowDuplicateOverride(boolean allowDuplicateOverride) {
            this.allowDuplicateOverride = allowDuplicateOverride;
        }

        public String getProductName() {
            return productName;
        }

        public void setProductName(String productName) {
            this.productName = productName;
        }

        public String getCategory() {
            return category;
        }

        public void setCategory(String category) {
            this.category = category;
        }

        public String getSku() {
            return sku;
        }

        public void setSku(String sku) {
            this.sku = sku;
        }

        public String getBrand() {
            return brand;
        }

        public void setBrand(String brand) {
            this.brand = brand;
        }

        public String getQualitySpecification() {
            return qualitySpecification;
        }

        public void setQualitySpecification(String qualitySpecification) {
            this.qualitySpecification = qualitySpecification;
        }

        public BigDecimal getQuantity() {
            return quantity;
        }

        public void setQuantity(BigDecimal quantity) {
            this.quantity = quantity;
        }

        public ProductUnit getUnit() {
            return unit;
        }

        public void setUnit(ProductUnit unit) {
            this.unit = unit;
        }

        public BigDecimal getUnitPrice() {
            return unitPrice;
        }

        public void setUnitPrice(BigDecimal unitPrice) {
            this.unitPrice = unitPrice;
        }

        public String getNotes() {
            return notes;
        }

        public void setNotes(String notes) {
            this.notes = notes;
        }
    }
}
