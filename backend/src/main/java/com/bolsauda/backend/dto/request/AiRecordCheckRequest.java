package com.bolsauda.backend.dto.request;

import com.bolsauda.backend.entity.enums.ProductUnit;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Request payload to check existing buyer business, supplier, and product records
 * before the user approves creation. Read-only — never persists records.
 */
public class AiRecordCheckRequest {

    private UUID businessId;
    private String buyerBusinessName;
    private String buyerBusinessType;

    private UUID selectedSupplierId;
    private String supplierName;
    private String proprietorName;
    private String enterpriseName;
    private String supplierPhone;

    @Valid
    private List<AiRecordCheckItemRequest> items;

    public AiRecordCheckRequest() {
    }

    public UUID getBusinessId() {
        return businessId;
    }

    public void setBusinessId(UUID businessId) {
        this.businessId = businessId;
    }

    public String getBuyerBusinessName() {
        return buyerBusinessName;
    }

    public void setBuyerBusinessName(String buyerBusinessName) {
        this.buyerBusinessName = buyerBusinessName;
    }

    public String getBuyerBusinessType() {
        return buyerBusinessType;
    }

    public void setBuyerBusinessType(String buyerBusinessType) {
        this.buyerBusinessType = buyerBusinessType;
    }

    public UUID getSelectedSupplierId() {
        return selectedSupplierId;
    }

    public void setSelectedSupplierId(UUID selectedSupplierId) {
        this.selectedSupplierId = selectedSupplierId;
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

    public String getSupplierPhone() {
        return supplierPhone;
    }

    public void setSupplierPhone(String supplierPhone) {
        this.supplierPhone = supplierPhone;
    }

    public List<AiRecordCheckItemRequest> getItems() {
        return items;
    }

    public void setItems(List<AiRecordCheckItemRequest> items) {
        this.items = items;
    }

    public static class AiRecordCheckItemRequest {

        private UUID selectedProductId;
        private String productName;
        private String category;
        private String sku;
        private ProductUnit unit;
        private String qualitySpecification;
        private BigDecimal quantity;
        private BigDecimal unitPrice;

        public AiRecordCheckItemRequest() {
        }

        public UUID getSelectedProductId() {
            return selectedProductId;
        }

        public void setSelectedProductId(UUID selectedProductId) {
            this.selectedProductId = selectedProductId;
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

        public ProductUnit getUnit() {
            return unit;
        }

        public void setUnit(ProductUnit unit) {
            this.unit = unit;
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

        public BigDecimal getUnitPrice() {
            return unitPrice;
        }

        public void setUnitPrice(BigDecimal unitPrice) {
            this.unitPrice = unitPrice;
        }
    }
}
