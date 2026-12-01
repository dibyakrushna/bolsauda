package com.bolsauda.backend.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * User-reviewed and explicitly confirmed quotation payload submitted from the frontend
 * after AI extraction and entity matching. Financial totals are intentionally excluded
 * so all calculations happen deterministically in the backend.
 */
public class AiConfirmedQuotationRequest {

    @NotNull(message = "Explicit user confirmation is required")
    @AssertTrue(message = "Quotation must be explicitly confirmed before saving")
    private Boolean confirmed;

    @NotNull(message = "Business ID is required")
    private UUID businessId;

    @NotNull(message = "Supplier ID is required")
    private UUID supplierId;

    @Size(max = 50, message = "Quotation number must not exceed 50 characters")
    private String quotationNumber;

    @NotNull(message = "Quotation date is required")
    private LocalDate quotationDate;

    private LocalDate expectedDeliveryDate;

    @DecimalMin(value = "0.00", message = "Transport charge must not be negative")
    private BigDecimal transportCharge;

    @DecimalMin(value = "0.00", message = "Other charges must not be negative")
    private BigDecimal otherCharges;

    @DecimalMin(value = "0.00", message = "Discount amount must not be negative")
    private BigDecimal discountAmount;

    @Size(max = 1000, message = "Notes must not exceed 1000 characters")
    private String notes;

    @NotEmpty(message = "At least one quotation item is required")
    @Valid
    private List<QuotationItemRequest> items;

    public AiConfirmedQuotationRequest() {
    }

    public Boolean getConfirmed() {
        return confirmed;
    }

    public void setConfirmed(Boolean confirmed) {
        this.confirmed = confirmed;
    }

    public UUID getBusinessId() {
        return businessId;
    }

    public void setBusinessId(UUID businessId) {
        this.businessId = businessId;
    }

    public UUID getSupplierId() {
        return supplierId;
    }

    public void setSupplierId(UUID supplierId) {
        this.supplierId = supplierId;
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

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public List<QuotationItemRequest> getItems() {
        return items;
    }

    public void setItems(List<QuotationItemRequest> items) {
        this.items = items;
    }
}
