package com.bolsauda.backend.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public class SupplierCreateRequest {
    @NotBlank(message = "Supplier name is required") @Size(max = 150, message = "Supplier name must not exceed 150 characters") private String supplierName;
    @NotNull(message = "Business ID is required") private UUID businessId;
    @Size(max = 150, message = "Contact person must not exceed 150 characters") private String contactPerson;
    @NotBlank(message = "Phone number is required") @Size(max = 20, message = "Phone number must not exceed 20 characters") private String phoneNumber;
    @Size(max = 20, message = "Alternate phone must not exceed 20 characters") private String alternatePhone;
    @Email(message = "Email must be valid") @Size(max = 255, message = "Email must not exceed 255 characters") private String email;
    @Size(max = 500, message = "Address must not exceed 500 characters") private String address;
    @Size(max = 100, message = "City must not exceed 100 characters") private String city;
    @Size(max = 100, message = "State must not exceed 100 characters") private String state;
    @Size(max = 1000, message = "Notes must not exceed 1000 characters") private String notes;
    public String getSupplierName() { return supplierName; } public void setSupplierName(String value) { supplierName = value; }
    public UUID getBusinessId() { return businessId; } public void setBusinessId(UUID value) { businessId = value; }
    public String getContactPerson() { return contactPerson; } public void setContactPerson(String value) { contactPerson = value; }
    public String getPhoneNumber() { return phoneNumber; } public void setPhoneNumber(String value) { phoneNumber = value; }
    public String getAlternatePhone() { return alternatePhone; } public void setAlternatePhone(String value) { alternatePhone = value; }
    public String getEmail() { return email; } public void setEmail(String value) { email = value; }
    public String getAddress() { return address; } public void setAddress(String value) { address = value; }
    public String getCity() { return city; } public void setCity(String value) { city = value; }
    public String getState() { return state; } public void setState(String value) { state = value; }
    public String getNotes() { return notes; } public void setNotes(String value) { notes = value; }
}
