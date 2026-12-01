package com.bolsauda.backend.dto.response;

import java.util.List;
import java.util.UUID;

/**
 * Business-scoped entity matching response for an AI-extracted quotation.
 */
public class AiQuotationMatchResponse {

    private UUID businessId;
    private AiEntityMatchResponse supplierMatch;
    private List<AiMatchedQuotationItemResponse> items;
    private boolean requiresManualSelection;
    private List<String> warnings;

    public AiQuotationMatchResponse() {
    }

    public AiQuotationMatchResponse(
            UUID businessId,
            AiEntityMatchResponse supplierMatch,
            List<AiMatchedQuotationItemResponse> items,
            boolean requiresManualSelection,
            List<String> warnings) {
        this.businessId = businessId;
        this.supplierMatch = supplierMatch;
        this.items = items;
        this.requiresManualSelection = requiresManualSelection;
        this.warnings = warnings;
    }

    public UUID getBusinessId() {
        return businessId;
    }

    public void setBusinessId(UUID businessId) {
        this.businessId = businessId;
    }

    public AiEntityMatchResponse getSupplierMatch() {
        return supplierMatch;
    }

    public void setSupplierMatch(AiEntityMatchResponse supplierMatch) {
        this.supplierMatch = supplierMatch;
    }

    public List<AiMatchedQuotationItemResponse> getItems() {
        return items;
    }

    public void setItems(List<AiMatchedQuotationItemResponse> items) {
        this.items = items;
    }

    public boolean isRequiresManualSelection() {
        return requiresManualSelection;
    }

    public void setRequiresManualSelection(boolean requiresManualSelection) {
        this.requiresManualSelection = requiresManualSelection;
    }

    public List<String> getWarnings() {
        return warnings;
    }

    public void setWarnings(List<String> warnings) {
        this.warnings = warnings;
    }
}
