package com.bolsauda.backend.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class BusinessCreateRequest {
    @NotBlank(message = "Business name is required") @Size(max = 150, message = "Business name must not exceed 150 characters")
    private String businessName;
    @NotBlank(message = "Business type is required") @Size(max = 100, message = "Business type must not exceed 100 characters")
    private String businessType;
    @Size(max = 20, message = "Phone number must not exceed 20 characters") private String phoneNumber;
    @Email(message = "Email must be valid") @Size(max = 255, message = "Email must not exceed 255 characters") private String email;
    @Size(max = 500, message = "Address must not exceed 500 characters") private String address;
    @Size(max = 100, message = "City must not exceed 100 characters") private String city;
    @Size(max = 100, message = "State must not exceed 100 characters") private String state;
    @Size(max = 20, message = "Pincode must not exceed 20 characters") private String pincode;

    public String getBusinessName() { return businessName; } public void setBusinessName(String businessName) { this.businessName = businessName; }
    public String getBusinessType() { return businessType; } public void setBusinessType(String businessType) { this.businessType = businessType; }
    public String getPhoneNumber() { return phoneNumber; } public void setPhoneNumber(String phoneNumber) { this.phoneNumber = phoneNumber; }
    public String getEmail() { return email; } public void setEmail(String email) { this.email = email; }
    public String getAddress() { return address; } public void setAddress(String address) { this.address = address; }
    public String getCity() { return city; } public void setCity(String city) { this.city = city; }
    public String getState() { return state; } public void setState(String state) { this.state = state; }
    public String getPincode() { return pincode; } public void setPincode(String pincode) { this.pincode = pincode; }
}
