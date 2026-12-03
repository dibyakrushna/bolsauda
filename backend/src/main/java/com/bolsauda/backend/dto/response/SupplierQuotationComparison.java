package com.bolsauda.backend.dto.response;

import com.bolsauda.backend.entity.enums.ProductUnit;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public class SupplierQuotationComparison {

    private UUID quotationId;
    private UUID supplierId;
    private String supplierName;
    private String quotationNumber;
    private String specification;
    private BigDecimal quotedQuantity;
    private ProductUnit unit;
    private BigDecimal unitPrice;
    private BigDecimal subtotal;
    private BigDecimal transportCharge;
    private BigDecimal loadingCharge;
    private BigDecimal unloadingCharge;
    private BigDecimal otherCharges;
    private BigDecimal discountAmount;
    private BigDecimal gstPercent;
    private BigDecimal gstAmount;
    private BigDecimal allocatedTotalAmount;
    private BigDecimal effectiveLandedUnitCost;
    private BigDecimal quotationSubtotal;
    private BigDecimal totalAmount;
    private boolean totalAmountComplete;
    private boolean multiItemQuotation;
    private int quotationItemCount;
    private String notes;
    private LocalDate quotationDate;
    private LocalDate expectedDeliveryDate;

    public SupplierQuotationComparison() {
    }

    public UUID getQuotationId() { return quotationId; }
    public void setQuotationId(UUID quotationId) { this.quotationId = quotationId; }
    public UUID getSupplierId() { return supplierId; }
    public void setSupplierId(UUID supplierId) { this.supplierId = supplierId; }
    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }
    public String getQuotationNumber() { return quotationNumber; }
    public void setQuotationNumber(String quotationNumber) { this.quotationNumber = quotationNumber; }
    public String getSpecification() { return specification; }
    public void setSpecification(String specification) { this.specification = specification; }
    public BigDecimal getQuotedQuantity() { return quotedQuantity; }
    public void setQuotedQuantity(BigDecimal quotedQuantity) { this.quotedQuantity = quotedQuantity; }
    public ProductUnit getUnit() { return unit; }
    public void setUnit(ProductUnit unit) { this.unit = unit; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public BigDecimal getSubtotal() { return subtotal; }
    public void setSubtotal(BigDecimal subtotal) { this.subtotal = subtotal; }
    public BigDecimal getTransportCharge() { return transportCharge; }
    public void setTransportCharge(BigDecimal transportCharge) { this.transportCharge = transportCharge; }
    public BigDecimal getLoadingCharge() { return loadingCharge; }
    public void setLoadingCharge(BigDecimal loadingCharge) { this.loadingCharge = loadingCharge; }
    public BigDecimal getUnloadingCharge() { return unloadingCharge; }
    public void setUnloadingCharge(BigDecimal unloadingCharge) { this.unloadingCharge = unloadingCharge; }
    public BigDecimal getOtherCharges() { return otherCharges; }
    public void setOtherCharges(BigDecimal otherCharges) { this.otherCharges = otherCharges; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public void setDiscountAmount(BigDecimal discountAmount) { this.discountAmount = discountAmount; }
    public BigDecimal getGstPercent() { return gstPercent; }
    public void setGstPercent(BigDecimal gstPercent) { this.gstPercent = gstPercent; }
    public BigDecimal getGstAmount() { return gstAmount; }
    public void setGstAmount(BigDecimal gstAmount) { this.gstAmount = gstAmount; }
    public BigDecimal getAllocatedTotalAmount() { return allocatedTotalAmount; }
    public void setAllocatedTotalAmount(BigDecimal allocatedTotalAmount) { this.allocatedTotalAmount = allocatedTotalAmount; }
    public BigDecimal getEffectiveLandedUnitCost() { return effectiveLandedUnitCost; }
    public void setEffectiveLandedUnitCost(BigDecimal effectiveLandedUnitCost) { this.effectiveLandedUnitCost = effectiveLandedUnitCost; }
    public BigDecimal getQuotationSubtotal() { return quotationSubtotal; }
    public void setQuotationSubtotal(BigDecimal quotationSubtotal) { this.quotationSubtotal = quotationSubtotal; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public boolean isTotalAmountComplete() { return totalAmountComplete; }
    public void setTotalAmountComplete(boolean totalAmountComplete) { this.totalAmountComplete = totalAmountComplete; }
    public boolean isMultiItemQuotation() { return multiItemQuotation; }
    public void setMultiItemQuotation(boolean multiItemQuotation) { this.multiItemQuotation = multiItemQuotation; }
    public int getQuotationItemCount() { return quotationItemCount; }
    public void setQuotationItemCount(int quotationItemCount) { this.quotationItemCount = quotationItemCount; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public LocalDate getQuotationDate() { return quotationDate; }
    public void setQuotationDate(LocalDate quotationDate) { this.quotationDate = quotationDate; }
    public LocalDate getExpectedDeliveryDate() { return expectedDeliveryDate; }
    public void setExpectedDeliveryDate(LocalDate expectedDeliveryDate) { this.expectedDeliveryDate = expectedDeliveryDate; }
}
