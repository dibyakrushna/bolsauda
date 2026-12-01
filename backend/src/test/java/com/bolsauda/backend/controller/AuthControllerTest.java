package com.bolsauda.backend.controller;

import com.bolsauda.backend.dto.response.AuthResponse;
import com.bolsauda.backend.exception.GlobalExceptionHandler;
import com.bolsauda.backend.service.AuthService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthControllerTest {

    @Test
    void registersUser() throws Exception {
        AuthService authService = Mockito.mock(AuthService.class);
        UUID userId = UUID.randomUUID();
        when(authService.register(any()))
                .thenReturn(new AuthResponse("jwt-token", "Bearer", 86400L, userId, "Ramesh Patel", "ramesh@bolsauda.in"));

        mvc(authService).perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Ramesh Patel\",\"email\":\"ramesh@bolsauda.in\",\"password\":\"secret123\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").value("jwt-token"))
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"));
    }

    @Test
    void logsInUser() throws Exception {
        AuthService authService = Mockito.mock(AuthService.class);
        UUID userId = UUID.randomUUID();
        when(authService.login(any()))
                .thenReturn(new AuthResponse("jwt-token", "Bearer", 86400L, userId, "Ramesh Patel", "ramesh@bolsauda.in"));

        mvc(authService).perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ramesh@bolsauda.in\",\"password\":\"secret123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").value("jwt-token"));
    }

    @Test
    void returnsUnauthorizedOnBadCredentials() throws Exception {
        AuthService authService = Mockito.mock(AuthService.class);
        when(authService.login(any())).thenThrow(new BadCredentialsException("Invalid email or password"));

        mvc(authService).perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ramesh@bolsauda.in\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void validatesRegistrationRequest() throws Exception {
        mvc(Mockito.mock(AuthService.class)).perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"));
    }

    private MockMvc mvc(AuthService authService) {
        return MockMvcBuilders.standaloneSetup(new AuthController(authService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }
}
