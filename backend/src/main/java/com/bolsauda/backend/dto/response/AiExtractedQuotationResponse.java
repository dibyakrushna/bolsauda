package com.bolsauda.backend.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class AiExtractedQuotationResponse {

    private String supplierName;
    private String proprietorName;
    private String enterpriseName;
    private String supplierPhone;
    private String quotationNumber;
    private LocalDate quotationDate;
    private LocalDate expectedDeliveryDate;
    private BigDecimal transportCharge;
    private BigDecimal loadingCharge;
    private BigDecimal unloadingCharge;
    private BigDecimal otherCharges;
    private BigDecimal discountAmount;
    private BigDecimal gstPercent;
    private BigDecimal taxAmount;
    private String paymentTerms;
    private Integer validityDays;
    private String validityText;
    private String notes;
    private List<AiExtractedQuotationItemResponse> items;
    private List<String> warnings;

    public AiExtractedQuotationResponse() {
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

    public Integer getValidityDays() {
        return validityDays;
    }

    public void setValidityDays(Integer validityDays) {
        this.validityDays = validityDays;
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

    public List<AiExtractedQuotationItemResponse> getItems() {
        return items;
    }

    public void setItems(List<AiExtractedQuotationItemResponse> items) {
        this.items = items;
    }

    public List<String> getWarnings() {
        return warnings;
    }

    public void setWarnings(List<String> warnings) {
        this.warnings = warnings;
    }
}
