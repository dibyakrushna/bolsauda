package com.bolsauda.backend.dto.response;

import com.bolsauda.backend.entity.enums.QuotationStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public class QuotationResponse {

    private UUID id;
    private UUID businessId;
    private String businessName;
    private UUID supplierId;
    private String supplierName;
    private String quotationNumber;
    private LocalDate quotationDate;
    private LocalDate expectedDeliveryDate;
    private BigDecimal transportCharge;
    private BigDecimal otherCharges;
    private BigDecimal discountAmount;
    /** Sum of all line totals. Always computable. */
    private BigDecimal subtotal;
    /**
     * Total = subtotal + transportCharge + otherCharges - discountAmount.
     * NULL when any charge is unknown (null), because an unknown charge must
     * never be silently treated as zero. See AGENTS.md business rules.
     */
    private BigDecimal totalAmount;
    /**
     * true  → all charges are known; totalAmount is a complete figure.
     * false → at least one charge is unknown; totalAmount is null.
     */
    private boolean totalAmountComplete;
    private String notes;
    private QuotationStatus status;
    private List<QuotationItemResponse> items;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public QuotationResponse() {
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getBusinessId() { return businessId; }
    public void setBusinessId(UUID businessId) { this.businessId = businessId; }
    public String getBusinessName() { return businessName; }
    public void setBusinessName(String businessName) { this.businessName = businessName; }
    public UUID getSupplierId() { return supplierId; }
    public void setSupplierId(UUID supplierId) { this.supplierId = supplierId; }
    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }
    public String getQuotationNumber() { return quotationNumber; }
    public void setQuotationNumber(String quotationNumber) { this.quotationNumber = quotationNumber; }
    public LocalDate getQuotationDate() { return quotationDate; }
    public void setQuotationDate(LocalDate quotationDate) { this.quotationDate = quotationDate; }
    public LocalDate getExpectedDeliveryDate() { return expectedDeliveryDate; }
    public void setExpectedDeliveryDate(LocalDate expectedDeliveryDate) { this.expectedDeliveryDate = expectedDeliveryDate; }
    public BigDecimal getTransportCharge() { return transportCharge; }
    public void setTransportCharge(BigDecimal transportCharge) { this.transportCharge = transportCharge; }
    public BigDecimal getOtherCharges() { return otherCharges; }
    public void setOtherCharges(BigDecimal otherCharges) { this.otherCharges = otherCharges; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public void setDiscountAmount(BigDecimal discountAmount) { this.discountAmount = discountAmount; }
    public BigDecimal getSubtotal() { return subtotal; }
    public void setSubtotal(BigDecimal subtotal) { this.subtotal = subtotal; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public boolean isTotalAmountComplete() { return totalAmountComplete; }
    public void setTotalAmountComplete(boolean totalAmountComplete) { this.totalAmountComplete = totalAmountComplete; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public QuotationStatus getStatus() { return status; }
    public void setStatus(QuotationStatus status) { this.status = status; }
    public List<QuotationItemResponse> getItems() { return items; }
    public void setItems(List<QuotationItemResponse> items) { this.items = items; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
