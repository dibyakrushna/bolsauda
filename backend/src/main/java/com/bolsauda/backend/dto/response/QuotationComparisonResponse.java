package com.bolsauda.backend.dto.response;

import com.bolsauda.backend.entity.enums.ProductUnit;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public class QuotationComparisonResponse {

    private UUID productId;
    private String productName;
    private BigDecimal requestedQuantity;
    private ProductUnit unit;
    private List<SupplierQuotationComparison> comparisons;

    public QuotationComparisonResponse() {
    }

    public UUID getProductId() { return productId; }
    public void setProductId(UUID productId) { this.productId = productId; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public BigDecimal getRequestedQuantity() { return requestedQuantity; }
    public void setRequestedQuantity(BigDecimal requestedQuantity) { this.requestedQuantity = requestedQuantity; }
    public ProductUnit getUnit() { return unit; }
    public void setUnit(ProductUnit unit) { this.unit = unit; }
    public List<SupplierQuotationComparison> getComparisons() { return comparisons; }
    public void setComparisons(List<SupplierQuotationComparison> comparisons) { this.comparisons = comparisons; }
}
