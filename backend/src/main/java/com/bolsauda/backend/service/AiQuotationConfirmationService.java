package com.bolsauda.backend.service;

import com.bolsauda.backend.dto.request.AiConfirmedQuotationRequest;
import com.bolsauda.backend.dto.response.QuotationResponse;

/**
 * Service for persisting an AI-extracted quotation only after explicit user review and confirmation.
 */
public interface AiQuotationConfirmationService {

    /**
     * Saves a user-reviewed and explicitly confirmed quotation via {@link QuotationService}.
     *
     * @param request confirmed quotation payload with corrected entities and line items
     * @return saved quotation with backend-computed financial totals
     */
    QuotationResponse confirmAndSaveQuotation(AiConfirmedQuotationRequest request);
}
