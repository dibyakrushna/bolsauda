package com.bolsauda.backend.dto.request;

import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public class PurchaseUpdateRequest {

    private LocalDate expectedDeliveryDate;

    @Size(max = 1000, message = "Notes must not exceed 1000 characters")
    private String notes;

    public PurchaseUpdateRequest() {
    }

    public LocalDate getExpectedDeliveryDate() { return expectedDeliveryDate; }
    public void setExpectedDeliveryDate(LocalDate expectedDeliveryDate) { this.expectedDeliveryDate = expectedDeliveryDate; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
