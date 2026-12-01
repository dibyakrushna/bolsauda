package com.bolsauda.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class AiTextExtractionRequest {

    @NotBlank(message = "Quotation text is required")
    @Size(max = 10000, message = "Quotation text must not exceed 10000 characters")
    private String quotationText;

    public AiTextExtractionRequest() {
    }

    public AiTextExtractionRequest(String quotationText) {
        this.quotationText = quotationText;
    }

    public String getQuotationText() {
        return quotationText;
    }

    public void setQuotationText(String quotationText) {
        this.quotationText = quotationText;
    }
}
