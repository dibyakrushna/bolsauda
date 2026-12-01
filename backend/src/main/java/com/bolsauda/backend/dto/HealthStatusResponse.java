package com.bolsauda.backend.dto;

import java.time.Instant;
import java.util.Map;

/** Aggregated health response across backend, database, and AI service. */
public record HealthStatusResponse(
        String status,
        String service,
        Instant timestamp,
        Map<String, ComponentHealth> dependencies) {

    public record ComponentHealth(String status, String detail) {}
}
