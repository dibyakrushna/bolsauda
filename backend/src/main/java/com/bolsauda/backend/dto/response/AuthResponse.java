package com.bolsauda.backend.dto.response;

import java.util.UUID;

public class AuthResponse {

    private String accessToken;
    private String tokenType;
    private long expiresIn;
    private UUID userId;
    private String fullName;
    private String email;

    public AuthResponse() {
    }

    public AuthResponse(
            String accessToken,
            String tokenType,
            long expiresIn,
            UUID userId,
            String fullName,
            String email) {
        this.accessToken = accessToken;
        this.tokenType = tokenType;
        this.expiresIn = expiresIn;
        this.userId = userId;
        this.fullName = fullName;
        this.email = email;
    }

    public String getAccessToken() { return accessToken; }
    public void setAccessToken(String accessToken) { this.accessToken = accessToken; }
    public String getTokenType() { return tokenType; }
    public void setTokenType(String tokenType) { this.tokenType = tokenType; }
    public long getExpiresIn() { return expiresIn; }
    public void setExpiresIn(long expiresIn) { this.expiresIn = expiresIn; }
    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
}
