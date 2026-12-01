package com.bolsauda.backend.dto.response;

/**
 * Pairs an AI-extracted quotation line item with its business product match result.
 */
public class AiMatchedQuotationItemResponse {

    private AiExtractedQuotationItemResponse item;
    private AiEntityMatchResponse productMatch;

    public AiMatchedQuotationItemResponse() {
    }

    public AiMatchedQuotationItemResponse(
            AiExtractedQuotationItemResponse item,
            AiEntityMatchResponse productMatch) {
        this.item = item;
        this.productMatch = productMatch;
    }

    public AiExtractedQuotationItemResponse getItem() {
        return item;
    }

    public void setItem(AiExtractedQuotationItemResponse item) {
        this.item = item;
    }

    public AiEntityMatchResponse getProductMatch() {
        return productMatch;
    }

    public void setProductMatch(AiEntityMatchResponse productMatch) {
        this.productMatch = productMatch;
    }
}
