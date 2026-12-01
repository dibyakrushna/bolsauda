package com.bolsauda.backend.dto.response;

import com.bolsauda.backend.entity.enums.ProductUnit;

import java.math.BigDecimal;
import java.util.UUID;

public class QuotationItemResponse {

    private UUID id;
    private UUID productId;
    private String productName;
    private BigDecimal quantity;
    private ProductUnit unit;
    private BigDecimal unitPrice;
    /** lineTotal = quantity × unitPrice. Calculated deterministically in Java. */
    private BigDecimal lineTotal;
    private String notes;

    public QuotationItemResponse() {
    }

    public QuotationItemResponse(UUID id, UUID productId, String productName,
                                  BigDecimal quantity, ProductUnit unit, BigDecimal unitPrice,
                                  BigDecimal lineTotal, String notes) {
        this.id = id;
        this.productId = productId;
        this.productName = productName;
        this.quantity = quantity;
        this.unit = unit;
        this.unitPrice = unitPrice;
        this.lineTotal = lineTotal;
        this.notes = notes;
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getProductId() { return productId; }
    public void setProductId(UUID productId) { this.productId = productId; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public ProductUnit getUnit() { return unit; }
    public void setUnit(ProductUnit unit) { this.unit = unit; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public BigDecimal getLineTotal() { return lineTotal; }
    public void setLineTotal(BigDecimal lineTotal) { this.lineTotal = lineTotal; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
