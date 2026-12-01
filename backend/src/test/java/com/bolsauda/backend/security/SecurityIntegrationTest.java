package com.bolsauda.backend.security;

import com.bolsauda.backend.config.SecurityConfig;
import com.bolsauda.backend.controller.AuthController;
import com.bolsauda.backend.controller.HealthController;
import com.bolsauda.backend.controller.SupplierController;
import com.bolsauda.backend.dto.HealthStatusResponse;
import com.bolsauda.backend.dto.response.AuthResponse;
import com.bolsauda.backend.entity.User;
import com.bolsauda.backend.repository.UserRepository;
import com.bolsauda.backend.service.AuthService;
import com.bolsauda.backend.service.SupplierService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {AuthController.class, HealthController.class, SupplierController.class})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class})
@TestPropertySource(properties = {
        "bolsauda.jwt.secret=bolsauda-test-secret-key-at-least-32-bytes",
        "bolsauda.jwt.expiration-ms=3600000"
})
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private SupplierService supplierService;

    @MockitoBean
    private com.bolsauda.backend.service.HealthCheckService healthCheckService;

    @MockitoBean
    private UserRepository userRepository;

    @Test
    void publicRegisterEndpointIsAccessibleWithoutToken() throws Exception {
        UUID userId = UUID.randomUUID();
        when(authService.register(any()))
                .thenReturn(new AuthResponse("token", "Bearer", 3600L, userId, "Ramesh Patel", "ramesh@bolsauda.in"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Ramesh Patel\",\"email\":\"ramesh@bolsauda.in\",\"password\":\"secret123\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void publicLoginEndpointIsAccessibleWithoutToken() throws Exception {
        UUID userId = UUID.randomUUID();
        when(authService.login(any()))
                .thenReturn(new AuthResponse("token", "Bearer", 3600L, userId, "Ramesh Patel", "ramesh@bolsauda.in"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ramesh@bolsauda.in\",\"password\":\"secret123\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void publicAggregatedHealthEndpointIsAccessibleWithoutToken() throws Exception {
        when(healthCheckService.checkHealth()).thenReturn(new HealthStatusResponse(
                "UP", "backend", Instant.parse("2026-12-01T00:00:00Z"), Map.of()));

        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk());
    }

    @Test
    void protectedEndpointRejectsUnauthenticatedRequest() throws Exception {
        mockMvc.perform(get("/api/suppliers")
                        .param("businessId", UUID.randomUUID().toString()))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void protectedEndpointRejectsInvalidToken() throws Exception {
        mockMvc.perform(get("/api/suppliers")
                        .param("businessId", UUID.randomUUID().toString())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpointAllowsValidTokenForActiveUser() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID businessId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setEmail("ramesh@bolsauda.in");
        user.setActive(true);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(supplierService.getSuppliersByBusiness(businessId)).thenReturn(List.of());

        String token = jwtService.generateToken(userId, "ramesh@bolsauda.in");

        mockMvc.perform(get("/api/suppliers")
                        .param("businessId", businessId.toString())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());
    }
}
