package com.bolsauda.backend.service.impl;

import com.bolsauda.backend.dto.request.AiConfirmedQuotationRequest;
import com.bolsauda.backend.dto.request.QuotationCreateRequest;
import com.bolsauda.backend.dto.response.QuotationResponse;
import com.bolsauda.backend.service.AiQuotationConfirmationService;
import com.bolsauda.backend.service.QuotationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Confirmation workflow implementation that validates explicit user confirmation and
 * delegates creation and all financial calculations to {@link QuotationService}.
 */
@Service
public class AiQuotationConfirmationServiceImpl implements AiQuotationConfirmationService {

    private final QuotationService quotationService;

    public AiQuotationConfirmationServiceImpl(QuotationService quotationService) {
        this.quotationService = quotationService;
    }

    @Override
    @Transactional
    public QuotationResponse confirmAndSaveQuotation(AiConfirmedQuotationRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Confirmed quotation request is required");
        }
        if (!Boolean.TRUE.equals(request.getConfirmed())) {
            throw new IllegalArgumentException("Quotation must be explicitly confirmed before saving");
        }
        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new IllegalArgumentException("At least one quotation item is required");
        }

        QuotationCreateRequest createRequest = new QuotationCreateRequest();
        createRequest.setBusinessId(request.getBusinessId());
        createRequest.setSupplierId(request.getSupplierId());
        createRequest.setQuotationNumber(request.getQuotationNumber());
        createRequest.setQuotationDate(request.getQuotationDate());
        createRequest.setExpectedDeliveryDate(request.getExpectedDeliveryDate());
        createRequest.setTransportCharge(request.getTransportCharge());
        createRequest.setOtherCharges(request.getOtherCharges());
        createRequest.setDiscountAmount(request.getDiscountAmount());
        createRequest.setNotes(request.getNotes());
        createRequest.setItems(request.getItems());

        return quotationService.createQuotation(createRequest);
    }
}
