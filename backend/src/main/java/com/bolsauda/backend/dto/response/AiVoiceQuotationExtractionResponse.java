package com.bolsauda.backend.dto.response;

import java.util.List;

public class AiVoiceQuotationExtractionResponse {

    private AiVoiceTranscriptionResponse transcription;
    private AiExtractedQuotationResponse quotation;
    private List<String> warnings;

    public AiVoiceQuotationExtractionResponse() {
    }

    public AiVoiceTranscriptionResponse getTranscription() {
        return transcription;
    }

    public void setTranscription(AiVoiceTranscriptionResponse transcription) {
        this.transcription = transcription;
    }

    public AiExtractedQuotationResponse getQuotation() {
        return quotation;
    }

    public void setQuotation(AiExtractedQuotationResponse quotation) {
        this.quotation = quotation;
    }

    public List<String> getWarnings() {
        return warnings;
    }

    public void setWarnings(List<String> warnings) {
        this.warnings = warnings;
    }
}
