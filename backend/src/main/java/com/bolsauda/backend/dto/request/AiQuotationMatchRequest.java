package com.bolsauda.backend.dto.request;

import com.bolsauda.backend.dto.response.AiExtractedQuotationResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * Request payload for matching AI-extracted quotation entities against a business's records.
 */
public class AiQuotationMatchRequest {

    @NotNull(message = "Business ID is required")
    private UUID businessId;

    @NotNull(message = "Extracted quotation is required")
    @Valid
    private AiExtractedQuotationResponse quotation;

    public AiQuotationMatchRequest() {
    }

    public AiQuotationMatchRequest(UUID businessId, AiExtractedQuotationResponse quotation) {
        this.businessId = businessId;
        this.quotation = quotation;
    }

    public UUID getBusinessId() {
        return businessId;
    }

    public void setBusinessId(UUID businessId) {
        this.businessId = businessId;
    }

    public AiExtractedQuotationResponse getQuotation() {
        return quotation;
    }

    public void setQuotation(AiExtractedQuotationResponse quotation) {
        this.quotation = quotation;
    }
}
