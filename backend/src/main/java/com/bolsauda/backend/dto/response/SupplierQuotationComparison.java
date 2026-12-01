package com.bolsauda.backend.dto.response;

import com.bolsauda.backend.entity.enums.ProductUnit;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public class SupplierQuotationComparison {

    private UUID quotationId;
    private UUID supplierId;
    private String supplierName;
    private BigDecimal quotedQuantity;
    private ProductUnit unit;
    private BigDecimal unitPrice;
    private BigDecimal subtotal;
    private BigDecimal transportCharge;
    private BigDecimal otherCharges;
    private BigDecimal totalAmount;
    private boolean totalAmountComplete;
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
    public BigDecimal getOtherCharges() { return otherCharges; }
    public void setOtherCharges(BigDecimal otherCharges) { this.otherCharges = otherCharges; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public boolean isTotalAmountComplete() { return totalAmountComplete; }
    public void setTotalAmountComplete(boolean totalAmountComplete) { this.totalAmountComplete = totalAmountComplete; }
    public LocalDate getQuotationDate() { return quotationDate; }
    public void setQuotationDate(LocalDate quotationDate) { this.quotationDate = quotationDate; }
    public LocalDate getExpectedDeliveryDate() { return expectedDeliveryDate; }
    public void setExpectedDeliveryDate(LocalDate expectedDeliveryDate) { this.expectedDeliveryDate = expectedDeliveryDate; }
}
