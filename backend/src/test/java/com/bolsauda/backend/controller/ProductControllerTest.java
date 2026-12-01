package com.bolsauda.backend.controller;

import com.bolsauda.backend.dto.response.ProductResponse;
import com.bolsauda.backend.entity.enums.ProductUnit;
import com.bolsauda.backend.exception.GlobalExceptionHandler;
import com.bolsauda.backend.service.ProductService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProductControllerTest {

    @Test
    void createsProduct() throws Exception {
        ProductService service = Mockito.mock(ProductService.class);
        UUID businessId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        when(service.createProduct(any())).thenReturn(response(productId, businessId));

        mvc(service).perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productName\":\"OPC Cement\",\"businessId\":\"" + businessId
                                + "\",\"unit\":\"BAG\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.businessId").value(businessId.toString()))
                .andExpect(jsonPath("$.data.unit").value("BAG"));
    }

    @Test
    void validatesProductCreation() throws Exception {
        mvc(Mockito.mock(ProductService.class))
                .perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"));
    }

    @Test
    void searchesWithBusinessScope() throws Exception {
        ProductService service = Mockito.mock(ProductService.class);
        UUID businessId = UUID.randomUUID();
        when(service.searchProducts(businessId, "Cement")).thenReturn(List.of());

        mvc(service).perform(get("/api/products/search")
                        .param("businessId", businessId.toString())
                        .param("keyword", "Cement"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    private MockMvc mvc(ProductService service) {
        return MockMvcBuilders
                .standaloneSetup(new ProductController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private ProductResponse response(UUID productId, UUID businessId) {
        LocalDateTime now = LocalDateTime.now();
        return new ProductResponse(productId, "OPC Cement", businessId, "Asha Hardware",
                "Cement", "CEM-50", ProductUnit.BAG, "Standard cement", true, now, now);
    }
}
