package com.bolsauda.backend.controller;

import com.bolsauda.backend.dto.response.SupplierResponse;
import com.bolsauda.backend.exception.GlobalExceptionHandler;
import com.bolsauda.backend.service.SupplierService;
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

class SupplierControllerTest {
    @Test void createsSupplier() throws Exception {
        SupplierService service = Mockito.mock(SupplierService.class); UUID businessId = UUID.randomUUID(); UUID supplierId = UUID.randomUUID();
        when(service.createSupplier(any())).thenReturn(response(supplierId, businessId));
        mvc(service).perform(post("/api/suppliers").contentType(MediaType.APPLICATION_JSON).content("{\"supplierName\":\"Asha Traders\",\"businessId\":\"" + businessId + "\",\"phoneNumber\":\"9876543210\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.success").value(true)).andExpect(jsonPath("$.data.businessId").value(businessId.toString()));
    }
    @Test void validatesSupplierCreation() throws Exception {
        mvc(Mockito.mock(SupplierService.class)).perform(post("/api/suppliers").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Validation failed"));
    }
    @Test void searchesWithBusinessScope() throws Exception {
        SupplierService service = Mockito.mock(SupplierService.class); UUID businessId = UUID.randomUUID();
        when(service.searchSuppliers(businessId, "Asha")).thenReturn(List.of());
        mvc(service).perform(get("/api/suppliers/search").param("businessId", businessId.toString()).param("keyword", "Asha"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
    }
    private MockMvc mvc(SupplierService service) { return MockMvcBuilders.standaloneSetup(new SupplierController(service)).setControllerAdvice(new GlobalExceptionHandler()).build(); }
    private SupplierResponse response(UUID supplierId, UUID businessId) { LocalDateTime now = LocalDateTime.now(); return new SupplierResponse(supplierId, "Asha Traders", businessId, "Asha Hardware", null, "9876543210", null, null, null, null, null, null, true, now, now); }
}
