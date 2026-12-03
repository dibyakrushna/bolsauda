package com.bolsauda.backend.dto.response;

import com.bolsauda.backend.entity.enums.ProductUnit;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class QuotationComparisonResponse {

    private UUID productId;
    private String productName;
    private String productCategory;
    private String productSpecification;
    private BigDecimal requestedQuantity;
    private ProductUnit unit;
    private UUID lowestUnitPriceQuotationId;
    private UUID lowestLandedCostQuotationId;
    private boolean fairComparisonAvailable;
    private boolean hasDifferentQuantities;
    private boolean hasIncompleteQuotations;
    private boolean hasMixedGstTreatment;
    private boolean hasSpecificationMismatch;
    private int excludedIncompatibleUnitCount;
    private String allocationMethodology;
    private List<String> warnings = new ArrayList<>();
    private List<SupplierQuotationComparison> comparisons = new ArrayList<>();

    public QuotationComparisonResponse() {
    }

    public UUID getProductId() { return productId; }
    public void setProductId(UUID productId) { this.productId = productId; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public String getProductCategory() { return productCategory; }
    public void setProductCategory(String productCategory) { this.productCategory = productCategory; }
    public String getProductSpecification() { return productSpecification; }
    public void setProductSpecification(String productSpecification) { this.productSpecification = productSpecification; }
    public BigDecimal getRequestedQuantity() { return requestedQuantity; }
    public void setRequestedQuantity(BigDecimal requestedQuantity) { this.requestedQuantity = requestedQuantity; }
    public ProductUnit getUnit() { return unit; }
    public void setUnit(ProductUnit unit) { this.unit = unit; }
    public UUID getLowestUnitPriceQuotationId() { return lowestUnitPriceQuotationId; }
    public void setLowestUnitPriceQuotationId(UUID lowestUnitPriceQuotationId) { this.lowestUnitPriceQuotationId = lowestUnitPriceQuotationId; }
    public UUID getLowestLandedCostQuotationId() { return lowestLandedCostQuotationId; }
    public void setLowestLandedCostQuotationId(UUID lowestLandedCostQuotationId) { this.lowestLandedCostQuotationId = lowestLandedCostQuotationId; }
    public boolean isFairComparisonAvailable() { return fairComparisonAvailable; }
    public void setFairComparisonAvailable(boolean fairComparisonAvailable) { this.fairComparisonAvailable = fairComparisonAvailable; }
    public boolean isHasDifferentQuantities() { return hasDifferentQuantities; }
    public void setHasDifferentQuantities(boolean hasDifferentQuantities) { this.hasDifferentQuantities = hasDifferentQuantities; }
    public boolean isHasIncompleteQuotations() { return hasIncompleteQuotations; }
    public void setHasIncompleteQuotations(boolean hasIncompleteQuotations) { this.hasIncompleteQuotations = hasIncompleteQuotations; }
    public boolean isHasMixedGstTreatment() { return hasMixedGstTreatment; }
    public void setHasMixedGstTreatment(boolean hasMixedGstTreatment) { this.hasMixedGstTreatment = hasMixedGstTreatment; }
    public boolean isHasSpecificationMismatch() { return hasSpecificationMismatch; }
    public void setHasSpecificationMismatch(boolean hasSpecificationMismatch) { this.hasSpecificationMismatch = hasSpecificationMismatch; }
    public int getExcludedIncompatibleUnitCount() { return excludedIncompatibleUnitCount; }
    public void setExcludedIncompatibleUnitCount(int excludedIncompatibleUnitCount) { this.excludedIncompatibleUnitCount = excludedIncompatibleUnitCount; }
    public String getAllocationMethodology() { return allocationMethodology; }
    public void setAllocationMethodology(String allocationMethodology) { this.allocationMethodology = allocationMethodology; }
    public List<String> getWarnings() { return warnings; }
    public void setWarnings(List<String> warnings) { this.warnings = warnings; }
    public List<SupplierQuotationComparison> getComparisons() { return comparisons; }
    public void setComparisons(List<SupplierQuotationComparison> comparisons) { this.comparisons = comparisons; }
}
