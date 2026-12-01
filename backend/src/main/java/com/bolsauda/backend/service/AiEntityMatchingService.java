package com.bolsauda.backend.service;

import com.bolsauda.backend.dto.response.AiExtractedQuotationResponse;
import com.bolsauda.backend.dto.response.AiQuotationMatchResponse;
import java.util.UUID;

/**
 * Service for matching AI-extracted supplier and product names against an authorized
 * business's existing supplier and product records without auto-creating entities.
 */
public interface AiEntityMatchingService {

    /**
     * Matches extracted supplier and line-item product names against the authorized business's records.
     *
     * @param businessId target business UUID owned by the authenticated user
     * @param quotation AI-extracted quotation data
     * @return match results with entity IDs, match status, candidates, and manual-selection flags
     */
    AiQuotationMatchResponse matchQuotationEntities(UUID businessId, AiExtractedQuotationResponse quotation);
}
