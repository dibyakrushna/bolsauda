package com.bolsauda.backend.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bolsauda.backend.dto.HealthStatusResponse;
import com.bolsauda.backend.dto.HealthStatusResponse.ComponentHealth;
import com.bolsauda.backend.security.JwtAuthenticationFilter;
import com.bolsauda.backend.service.HealthCheckService;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(HealthController.class)
@AutoConfigureMockMvc(addFilters = false)
class HealthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private HealthCheckService healthCheckService;

    @MockitoBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Test
    void returnsOkWhenAllDependenciesAreUp() throws Exception {
        HealthStatusResponse response = new HealthStatusResponse(
                "UP",
                "backend",
                Instant.parse("2026-11-30T00:00:00Z"),
                Map.of(
                        "database", new ComponentHealth("UP", "PostgreSQL reachable"),
                        "aiService", new ComponentHealth("UP", "FastAPI ai-service reachable")));
        when(healthCheckService.checkHealth()).thenReturn(response);

        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.service").value("backend"))
                .andExpect(jsonPath("$.dependencies.database.status").value("UP"))
                .andExpect(jsonPath("$.dependencies.aiService.status").value("UP"));
    }

    @Test
    void returnsServiceUnavailableWhenDependencyIsDown() throws Exception {
        HealthStatusResponse response = new HealthStatusResponse(
                "DEGRADED",
                "backend",
                Instant.parse("2026-11-30T00:00:00Z"),
                Map.of(
                        "database", new ComponentHealth("UP", "PostgreSQL reachable"),
                        "aiService", new ComponentHealth("DOWN", "Connection refused")));
        when(healthCheckService.checkHealth()).thenReturn(response);

        mockMvc.perform(get("/api/health"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value("DEGRADED"))
                .andExpect(jsonPath("$.dependencies.aiService.status").value("DOWN"));
    }
}
