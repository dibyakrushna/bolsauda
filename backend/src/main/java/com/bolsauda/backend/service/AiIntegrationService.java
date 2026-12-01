package com.bolsauda.backend.service;

import com.bolsauda.backend.dto.response.AiExtractedQuotationResponse;
import com.bolsauda.backend.dto.response.AiVoiceQuotationExtractionResponse;
import com.bolsauda.backend.dto.response.AiVoiceTranscriptionResponse;
import org.springframework.web.multipart.MultipartFile;

/**
 * Service interface for communicating with the FastAPI AI service.
 */
public interface AiIntegrationService {

    /**
     * Extracts structured quotation details from raw text via the AI service.
     *
     * @param quotationText raw quotation text
     * @return extracted quotation data and warnings
     */
    AiExtractedQuotationResponse extractQuotationFromText(String quotationText);

    /**
     * Transcribes an audio file and extracts structured quotation details via the AI service.
     *
     * @param audioFile uploaded audio file
     * @return transcription, extracted quotation data, and warnings
     */
    default AiVoiceQuotationExtractionResponse extractQuotationFromVoice(MultipartFile audioFile) {
        return extractQuotationFromVoice(audioFile, null);
    }

    /**
     * Transcribes an audio file with an optional language hint and extracts structured quotation details.
     *
     * @param audioFile uploaded audio file
     * @param languageHint optional language hint (e.g. en, hi, or)
     * @return transcription, extracted quotation data, and warnings
     */
    AiVoiceQuotationExtractionResponse extractQuotationFromVoice(MultipartFile audioFile, String languageHint);

    /**
     * Transcribes an audio file into text via the AI service.
     *
     * @param audioFile uploaded audio file
     * @return transcription text, detected language, and provider
     */
    default AiVoiceTranscriptionResponse transcribeAudio(MultipartFile audioFile) {
        return transcribeAudio(audioFile, null);
    }

    /**
     * Transcribes an audio file into text with an optional language hint via the AI service.
     *
     * @param audioFile uploaded audio file
     * @param languageHint optional language hint (e.g. en, hi, or)
     * @return transcription text, detected language, and provider
     */
    AiVoiceTranscriptionResponse transcribeAudio(MultipartFile audioFile, String languageHint);
}
