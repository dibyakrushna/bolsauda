package com.bolsauda.backend.controller;

import com.bolsauda.backend.dto.response.QuotationResponse;
import com.bolsauda.backend.entity.enums.QuotationStatus;
import com.bolsauda.backend.exception.GlobalExceptionHandler;
import com.bolsauda.backend.service.QuotationService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class QuotationControllerTest {

    @Test
    void createsQuotation() throws Exception {
        QuotationService service = Mockito.mock(QuotationService.class);
        UUID businessId = UUID.randomUUID();
        UUID supplierId = UUID.randomUUID();
        UUID quotationId = UUID.randomUUID();
        when(service.createQuotation(any())).thenReturn(response(quotationId, businessId, supplierId));

        mvc(service).perform(post("/api/quotations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"businessId\":\"" + businessId + "\",\"supplierId\":\"" + supplierId + "\","
                                + "\"quotationDate\":\"2026-11-30\","
                                + "\"items\":[{\"productId\":\"" + UUID.randomUUID() + "\","
                                + "\"quantity\":50,\"unit\":\"BAG\",\"unitPrice\":340.00}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("DRAFT"));
    }

    @Test
    void validatesQuotationCreation() throws Exception {
        mvc(Mockito.mock(QuotationService.class))
                .perform(post("/api/quotations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"));
    }

    @Test
    void listsQuotationsForBusiness() throws Exception {
        QuotationService service = Mockito.mock(QuotationService.class);
        UUID businessId = UUID.randomUUID();
        when(service.getQuotationsByBusiness(businessId)).thenReturn(List.of());

        mvc(service).perform(get("/api/quotations").param("businessId", businessId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    private MockMvc mvc(QuotationService service) {
        return MockMvcBuilders.standaloneSetup(new QuotationController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private QuotationResponse response(UUID id, UUID businessId, UUID supplierId) {
        QuotationResponse r = new QuotationResponse();
        r.setId(id);
        r.setBusinessId(businessId);
        r.setBusinessName("Asha Hardware");
        r.setSupplierId(supplierId);
        r.setSupplierName("Sharma Traders");
        r.setQuotationDate(LocalDate.now());
        r.setStatus(QuotationStatus.DRAFT);
        r.setSubtotal(new BigDecimal("17000.00"));
        r.setTotalAmount(new BigDecimal("17500.00"));
        r.setTotalAmountComplete(true);
        r.setItems(List.of());
        r.setCreatedAt(LocalDateTime.now());
        r.setUpdatedAt(LocalDateTime.now());
        return r;
    }
}
