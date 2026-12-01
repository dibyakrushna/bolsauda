package com.bolsauda.backend.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.bolsauda.backend.dto.request.AiConfirmedQuotationRequest;
import com.bolsauda.backend.dto.request.QuotationCreateRequest;
import com.bolsauda.backend.dto.request.QuotationItemRequest;
import com.bolsauda.backend.dto.response.QuotationResponse;
import com.bolsauda.backend.entity.enums.ProductUnit;
import com.bolsauda.backend.service.QuotationService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

class AiQuotationConfirmationServiceImplTest {

    private QuotationService quotationService;
    private AiQuotationConfirmationServiceImpl service;

    @BeforeEach
    void setUp() {
        quotationService = Mockito.mock(QuotationService.class);
        service = new AiQuotationConfirmationServiceImpl(quotationService);
    }

    @Test
    void rejectsNullOrUnconfirmedQuotationWithoutCallingQuotationService() {
        assertThrows(IllegalArgumentException.class, () -> service.confirmAndSaveQuotation(null));

        AiConfirmedQuotationRequest unconfirmed = validRequest();
        unconfirmed.setConfirmed(false);
        assertThrows(IllegalArgumentException.class, () -> service.confirmAndSaveQuotation(unconfirmed));

        AiConfirmedQuotationRequest nullConfirmed = validRequest();
        nullConfirmed.setConfirmed(null);
        assertThrows(IllegalArgumentException.class, () -> service.confirmAndSaveQuotation(nullConfirmed));

        verifyNoInteractions(quotationService);
    }

    @Test
    void rejectsEmptyItemsWithoutCallingQuotationService() {
        AiConfirmedQuotationRequest request = validRequest();
        request.setItems(List.of());

        assertThrows(IllegalArgumentException.class, () -> service.confirmAndSaveQuotation(request));
        verifyNoInteractions(quotationService);
    }

    @Test
    void delegatesConfirmedQuotationToQuotationServiceAndReturnsSavedResponse() {
        AiConfirmedQuotationRequest request = validRequest();
        QuotationResponse saved = new QuotationResponse();
        saved.setId(UUID.randomUUID());
        saved.setBusinessId(request.getBusinessId());
        saved.setSupplierId(request.getSupplierId());
        saved.setSubtotal(new BigDecimal("19750.00"));
        saved.setTotalAmount(new BigDecimal("20250.00"));
        saved.setTotalAmountComplete(true);

        when(quotationService.createQuotation(any(QuotationCreateRequest.class))).thenReturn(saved);

        QuotationResponse result = service.confirmAndSaveQuotation(request);

        assertSame(saved, result);

        ArgumentCaptor<QuotationCreateRequest> captor = ArgumentCaptor.forClass(QuotationCreateRequest.class);
        verify(quotationService).createQuotation(captor.capture());
        QuotationCreateRequest forwarded = captor.getValue();
        assertEquals(request.getBusinessId(), forwarded.getBusinessId());
        assertEquals(request.getSupplierId(), forwarded.getSupplierId());
        assertEquals("Q-2026-01", forwarded.getQuotationNumber());
        assertEquals(LocalDate.of(2026, 11, 30), forwarded.getQuotationDate());
        assertEquals(new BigDecimal("500.00"), forwarded.getTransportCharge());
        assertEquals(1, forwarded.getItems().size());
    }

    private AiConfirmedQuotationRequest validRequest() {
        QuotationItemRequest item = new QuotationItemRequest();
        item.setProductId(UUID.randomUUID());
        item.setQuantity(new BigDecimal("50"));
        item.setUnit(ProductUnit.BAG);
        item.setUnitPrice(new BigDecimal("395.00"));

        AiConfirmedQuotationRequest request = new AiConfirmedQuotationRequest();
        request.setConfirmed(true);
        request.setBusinessId(UUID.randomUUID());
        request.setSupplierId(UUID.randomUUID());
        request.setQuotationNumber("Q-2026-01");
        request.setQuotationDate(LocalDate.of(2026, 11, 30));
        request.setTransportCharge(new BigDecimal("500.00"));
        request.setItems(List.of(item));
        return request;
    }
}
