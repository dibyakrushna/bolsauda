package com.bolsauda.backend.controller;

import com.bolsauda.backend.dto.response.UserResponse;
import com.bolsauda.backend.exception.GlobalExceptionHandler;
import com.bolsauda.backend.service.UserService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserControllerTest {

    @Test
    void createsUserAndReturnsCreatedResponse() throws Exception {
        UserService userService = Mockito.mock(UserService.class);
        UUID id = UUID.randomUUID();
        when(userService.createUser(any())).thenReturn(response(id));
        MockMvc mvc = mvc(userService);

        mvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Test User\",\"email\":\"user@example.com\",\"password\":\"password123\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("User created successfully"))
                .andExpect(jsonPath("$.data.id").value(id.toString()))
                .andExpect(jsonPath("$.data.password").doesNotExist());
    }

    @Test
    void returnsValidationErrorForInvalidCreateRequest() throws Exception {
        MockMvc mvc = mvc(Mockito.mock(UserService.class));

        mvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Validation failed"));
    }

    @Test
    void returnsAllUsers() throws Exception {
        UserService userService = Mockito.mock(UserService.class);
        when(userService.getAllUsers()).thenReturn(List.of(response(UUID.randomUUID())));

        mvc(userService).perform(get("/api/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data", hasSize(1)));
    }

    private MockMvc mvc(UserService userService) {
        return MockMvcBuilders.standaloneSetup(new UserController(userService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private UserResponse response(UUID id) {
        LocalDateTime now = LocalDateTime.now();
        return new UserResponse(id, "Test User", "user@example.com", null, true, now, now);
    }
}
