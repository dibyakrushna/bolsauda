package com.bolsauda.backend.dto.response;

import java.util.List;
import java.util.UUID;

/**
 * Outcome of an atomic approval-based record creation and quotation persistence operation.
 */
public class AiApproveCreateResponse {

    private QuotationResponse quotation;
    private UUID businessId;
    private String businessName;
    private boolean businessCreated;
    private UUID supplierId;
    private String supplierName;
    private boolean supplierCreated;
    private List<UUID> createdProductIds;
    private List<UUID> reusedProductIds;

    public AiApproveCreateResponse() {
    }

    public AiApproveCreateResponse(
            QuotationResponse quotation,
            UUID businessId,
            String businessName,
            boolean businessCreated,
            UUID supplierId,
            String supplierName,
            boolean supplierCreated,
            List<UUID> createdProductIds,
            List<UUID> reusedProductIds) {
        this.quotation = quotation;
        this.businessId = businessId;
        this.businessName = businessName;
        this.businessCreated = businessCreated;
        this.supplierId = supplierId;
        this.supplierName = supplierName;
        this.supplierCreated = supplierCreated;
        this.createdProductIds = createdProductIds;
        this.reusedProductIds = reusedProductIds;
    }

    public QuotationResponse getQuotation() {
        return quotation;
    }

    public void setQuotation(QuotationResponse quotation) {
        this.quotation = quotation;
    }

    public UUID getBusinessId() {
        return businessId;
    }

    public void setBusinessId(UUID businessId) {
        this.businessId = businessId;
    }

    public String getBusinessName() {
        return businessName;
    }

    public void setBusinessName(String businessName) {
        this.businessName = businessName;
    }

    public boolean isBusinessCreated() {
        return businessCreated;
    }

    public void setBusinessCreated(boolean businessCreated) {
        this.businessCreated = businessCreated;
    }

    public UUID getSupplierId() {
        return supplierId;
    }

    public void setSupplierId(UUID supplierId) {
        this.supplierId = supplierId;
    }

    public String getSupplierName() {
        return supplierName;
    }

    public void setSupplierName(String supplierName) {
        this.supplierName = supplierName;
    }

    public boolean isSupplierCreated() {
        return supplierCreated;
    }

    public void setSupplierCreated(boolean supplierCreated) {
        this.supplierCreated = supplierCreated;
    }

    public List<UUID> getCreatedProductIds() {
        return createdProductIds;
    }

    public void setCreatedProductIds(List<UUID> createdProductIds) {
        this.createdProductIds = createdProductIds;
    }

    public List<UUID> getReusedProductIds() {
        return reusedProductIds;
    }

    public void setReusedProductIds(List<UUID> reusedProductIds) {
        this.reusedProductIds = reusedProductIds;
    }
}
