package com.bolsauda.backend.dto.response;

import java.time.LocalDateTime;
import java.util.UUID;

public class BusinessResponse {
    private UUID id;
    private String businessName;
    private String businessType;
    private UUID ownerId;
    private String ownerName;
    private String phoneNumber;
    private String email;
    private String address;
    private String city;
    private String state;
    private String pincode;
    private Boolean active;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public BusinessResponse() { }

    public BusinessResponse(UUID id, String businessName, String businessType, UUID ownerId, String ownerName,
                            String phoneNumber, String email, String address, String city, String state, String pincode,
                            Boolean active, LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.id = id; this.businessName = businessName; this.businessType = businessType; this.ownerId = ownerId;
        this.ownerName = ownerName; this.phoneNumber = phoneNumber; this.email = email; this.address = address;
        this.city = city; this.state = state; this.pincode = pincode; this.active = active;
        this.createdAt = createdAt; this.updatedAt = updatedAt;
    }
    public UUID getId() { return id; } public void setId(UUID id) { this.id = id; }
    public String getBusinessName() { return businessName; } public void setBusinessName(String businessName) { this.businessName = businessName; }
    public String getBusinessType() { return businessType; } public void setBusinessType(String businessType) { this.businessType = businessType; }
    public UUID getOwnerId() { return ownerId; } public void setOwnerId(UUID ownerId) { this.ownerId = ownerId; }
    public String getOwnerName() { return ownerName; } public void setOwnerName(String ownerName) { this.ownerName = ownerName; }
    public String getPhoneNumber() { return phoneNumber; } public void setPhoneNumber(String phoneNumber) { this.phoneNumber = phoneNumber; }
    public String getEmail() { return email; } public void setEmail(String email) { this.email = email; }
    public String getAddress() { return address; } public void setAddress(String address) { this.address = address; }
    public String getCity() { return city; } public void setCity(String city) { this.city = city; }
    public String getState() { return state; } public void setState(String state) { this.state = state; }
    public String getPincode() { return pincode; } public void setPincode(String pincode) { this.pincode = pincode; }
    public Boolean getActive() { return active; } public void setActive(Boolean active) { this.active = active; }
    public LocalDateTime getCreatedAt() { return createdAt; } public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; } public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
