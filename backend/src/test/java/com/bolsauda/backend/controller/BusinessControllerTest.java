package com.bolsauda.backend.controller;

import com.bolsauda.backend.dto.response.BusinessResponse;
import com.bolsauda.backend.exception.GlobalExceptionHandler;
import com.bolsauda.backend.service.BusinessService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class BusinessControllerTest {

    @Test
    void createsBusinessAndReturnsCreatedResponse() throws Exception {
        BusinessService service = Mockito.mock(BusinessService.class);
        UUID businessId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        when(service.createBusiness(any())).thenReturn(response(businessId, ownerId));

        mvc(service).perform(post("/api/businesses").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"businessName\":\"Asha Hardware\",\"businessType\":\"Hardware\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Business created successfully"))
                .andExpect(jsonPath("$.data.id").value(businessId.toString()))
                .andExpect(jsonPath("$.data.ownerId").value(ownerId.toString()));
    }

    @Test
    void rejectsInvalidBusinessRequest() throws Exception {
        mvc(Mockito.mock(BusinessService.class)).perform(post("/api/businesses").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Validation failed"));
    }

    private MockMvc mvc(BusinessService service) {
        return MockMvcBuilders.standaloneSetup(new BusinessController(service))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    private BusinessResponse response(UUID businessId, UUID ownerId) {
        LocalDateTime now = LocalDateTime.now();
        return new BusinessResponse(businessId, "Asha Hardware", "Hardware", ownerId, "Asha Patel", null, null,
                null, null, null, null, true, now, now);
    }
}
