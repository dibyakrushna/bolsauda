package com.bolsauda.backend.dto.response;

import java.time.LocalDateTime;
import java.util.UUID;

public class SupplierResponse {
    private UUID id; private String supplierName; private UUID businessId; private String businessName;
    private String contactPerson; private String phoneNumber; private String alternatePhone; private String email;
    private String address; private String city; private String state; private String notes; private Boolean active;
    private LocalDateTime createdAt; private LocalDateTime updatedAt;
    public SupplierResponse() { }
    public SupplierResponse(UUID id, String supplierName, UUID businessId, String businessName, String contactPerson,
                            String phoneNumber, String alternatePhone, String email, String address, String city,
                            String state, String notes, Boolean active, LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.id = id; this.supplierName = supplierName; this.businessId = businessId; this.businessName = businessName;
        this.contactPerson = contactPerson; this.phoneNumber = phoneNumber; this.alternatePhone = alternatePhone;
        this.email = email; this.address = address; this.city = city; this.state = state; this.notes = notes;
        this.active = active; this.createdAt = createdAt; this.updatedAt = updatedAt;
    }
    public UUID getId() { return id; } public void setId(UUID value) { id = value; }
    public String getSupplierName() { return supplierName; } public void setSupplierName(String value) { supplierName = value; }
    public UUID getBusinessId() { return businessId; } public void setBusinessId(UUID value) { businessId = value; }
    public String getBusinessName() { return businessName; } public void setBusinessName(String value) { businessName = value; }
    public String getContactPerson() { return contactPerson; } public void setContactPerson(String value) { contactPerson = value; }
    public String getPhoneNumber() { return phoneNumber; } public void setPhoneNumber(String value) { phoneNumber = value; }
    public String getAlternatePhone() { return alternatePhone; } public void setAlternatePhone(String value) { alternatePhone = value; }
    public String getEmail() { return email; } public void setEmail(String value) { email = value; }
    public String getAddress() { return address; } public void setAddress(String value) { address = value; }
    public String getCity() { return city; } public void setCity(String value) { city = value; }
    public String getState() { return state; } public void setState(String value) { state = value; }
    public String getNotes() { return notes; } public void setNotes(String value) { notes = value; }
    public Boolean getActive() { return active; } public void setActive(Boolean value) { active = value; }
    public LocalDateTime getCreatedAt() { return createdAt; } public void setCreatedAt(LocalDateTime value) { createdAt = value; }
    public LocalDateTime getUpdatedAt() { return updatedAt; } public void setUpdatedAt(LocalDateTime value) { updatedAt = value; }
}
