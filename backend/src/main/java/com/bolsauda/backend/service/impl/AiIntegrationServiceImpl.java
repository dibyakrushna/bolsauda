package com.bolsauda.backend.service.impl;

import com.bolsauda.backend.dto.request.AiTextExtractionRequest;
import com.bolsauda.backend.dto.response.AiExtractedQuotationResponse;
import com.bolsauda.backend.dto.response.AiVoiceQuotationExtractionResponse;
import com.bolsauda.backend.dto.response.AiVoiceTranscriptionResponse;
import com.bolsauda.backend.exception.AiServiceException;
import com.bolsauda.backend.service.AiIntegrationService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.multipart.MultipartFile;

/**
 * RestClient-based implementation of {@link AiIntegrationService} that delegates
 * text extraction, voice extraction, and audio transcription to the FastAPI AI service.
 */
@Service
public class AiIntegrationServiceImpl implements AiIntegrationService {

    private static final Logger log = LoggerFactory.getLogger(AiIntegrationServiceImpl.class);

    private static final String EXTRACT_TEXT_PATH = "/api/v1/quotations/extract-text";
    private static final String EXTRACT_VOICE_PATH = "/api/v1/quotations/extract-voice";
    private static final String TRANSCRIBE_AUDIO_PATH = "/api/v1/voice/transcribe";
    private static final String DEFAULT_AUDIO_FILENAME = "audio.wav";

    private final RestClient aiServiceRestClient;
    private final ObjectMapper objectMapper;

    public AiIntegrationServiceImpl(
            @Qualifier("aiServiceRestClient") RestClient aiServiceRestClient,
            ObjectMapper objectMapper) {
        this.aiServiceRestClient = aiServiceRestClient;
        this.objectMapper = objectMapper;
    }

    @Override
    public AiExtractedQuotationResponse extractQuotationFromText(String quotationText) {
        if (quotationText == null || quotationText.isBlank()) {
            throw new IllegalArgumentException("Quotation text must not be blank");
        }

        AiTextExtractionRequest request = new AiTextExtractionRequest(quotationText);
        AiExtractedQuotationResponse response = executeAiCall("extract quotation from text", () ->
                aiServiceRestClient
                        .post()
                        .uri(EXTRACT_TEXT_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(request)
                        .retrieve()
                        .body(AiExtractedQuotationResponse.class));

        validateExtractedQuotation(response);
        return response;
    }

    @Override
    public AiVoiceQuotationExtractionResponse extractQuotationFromVoice(
            MultipartFile audioFile,
            String languageHint) {
        AiVoiceQuotationExtractionResponse response = postAudioMultipart(
                EXTRACT_VOICE_PATH,
                "extract quotation from voice",
                audioFile,
                languageHint,
                AiVoiceQuotationExtractionResponse.class);

        if (response == null || response.getTranscription() == null || response.getQuotation() == null) {
            throw new AiServiceException(
                    HttpStatus.BAD_GATEWAY,
                    "AI service returned an incomplete voice quotation response");
        }
        validateTranscription(response.getTranscription());
        validateExtractedQuotation(response.getQuotation());
        return response;
    }

    @Override
    public AiVoiceTranscriptionResponse transcribeAudio(MultipartFile audioFile, String languageHint) {
        AiVoiceTranscriptionResponse response = postAudioMultipart(
                TRANSCRIBE_AUDIO_PATH,
                "transcribe audio",
                audioFile,
                languageHint,
                AiVoiceTranscriptionResponse.class);

        validateTranscription(response);
        return response;
    }

    private <T> T postAudioMultipart(
            String path,
            String operation,
            MultipartFile audioFile,
            String languageHint,
            Class<T> responseType) {
        if (audioFile == null || audioFile.isEmpty()) {
            throw new IllegalArgumentException("Audio file must not be empty");
        }

        MultiValueMap<String, Object> body = buildAudioMultipartBody(audioFile, languageHint);
        return executeAiCall(operation, () ->
                aiServiceRestClient
                        .post()
                        .uri(path)
                        .contentType(MediaType.MULTIPART_FORM_DATA)
                        .body(body)
                        .retrieve()
                        .body(responseType));
    }

    private MultiValueMap<String, Object> buildAudioMultipartBody(
            MultipartFile audioFile,
            String languageHint) {
        byte[] bytes;
        try {
            bytes = audioFile.getBytes();
        } catch (IOException ex) {
            throw new IllegalArgumentException("Failed to read uploaded audio file", ex);
        }

        String filename = (audioFile.getOriginalFilename() != null && !audioFile.getOriginalFilename().isBlank())
                ? audioFile.getOriginalFilename()
                : DEFAULT_AUDIO_FILENAME;

        ByteArrayResource resource = new ByteArrayResource(bytes) {
            @Override
            public String getFilename() {
                return filename;
            }
        };

        HttpHeaders fileHeaders = new HttpHeaders();
        if (audioFile.getContentType() != null && !audioFile.getContentType().isBlank()) {
            fileHeaders.setContentType(MediaType.parseMediaType(audioFile.getContentType()));
        }

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new HttpEntity<>(resource, fileHeaders));
        if (languageHint != null && !languageHint.isBlank()) {
            body.add("language_hint", languageHint.trim());
        }
        return body;
    }

    private <T> T executeAiCall(String operation, Supplier<T> call) {
        try {
            T result = call.get();
            if (result == null) {
                throw new AiServiceException(
                        HttpStatus.BAD_GATEWAY,
                        "AI service returned an empty response while attempting to " + operation);
            }
            return result;
        } catch (AiServiceException ex) {
            throw ex;
        } catch (ResourceAccessException ex) {
            if (isTimeout(ex)) {
                throw timeoutException(operation, ex);
            }
            log.warn("AI service connection failed during {}: {}", operation, ex.getMessage());
            throw new AiServiceException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Unable to connect to AI service while attempting to " + operation,
                    ex);
        } catch (RestClientResponseException ex) {
            throw mapHttpError(operation, ex);
        } catch (RestClientException ex) {
            if (isTimeout(ex)) {
                throw timeoutException(operation, ex);
            }
            log.warn("Invalid response from AI service during {}: {}", operation, ex.getMessage());
            throw new AiServiceException(
                    HttpStatus.BAD_GATEWAY,
                    "Invalid response received from AI service while attempting to " + operation,
                    ex);
        }
    }

    private AiServiceException timeoutException(String operation, Throwable ex) {
        log.warn("AI service timed out during {}: {}", operation, ex.getMessage());
        return new AiServiceException(
                HttpStatus.GATEWAY_TIMEOUT,
                "AI service request timed out while attempting to " + operation,
                ex);
    }

    private AiServiceException mapHttpError(String operation, RestClientResponseException ex) {
        int rawStatus = ex.getStatusCode().value();
        String detail = extractDetailMessage(ex);
        log.warn("AI service returned HTTP {} during {}: {}", rawStatus, operation, detail);

        if (ex.getStatusCode().is4xxClientError()) {
            HttpStatus mappedStatus = switch (rawStatus) {
                case 400 -> HttpStatus.BAD_REQUEST;
                case 413 -> HttpStatus.PAYLOAD_TOO_LARGE;
                case 422 -> HttpStatus.UNPROCESSABLE_ENTITY;
                default -> HttpStatus.BAD_GATEWAY;
            };
            String message = detail != null
                    ? detail
                    : "AI service rejected the request while attempting to " + operation;
            return new AiServiceException(mappedStatus, message, ex);
        }

        String message = detail != null
                ? "AI service failed while attempting to " + operation + ": " + detail
                : "AI service failed with status " + rawStatus + " while attempting to " + operation;
        return new AiServiceException(HttpStatus.BAD_GATEWAY, message, ex);
    }

    private String extractDetailMessage(RestClientResponseException ex) {
        String responseBody = ex.getResponseBodyAsString();
        if (responseBody == null || responseBody.isBlank()) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(responseBody);
            if (node.hasNonNull("detail")) {
                JsonNode detailNode = node.get("detail");
                return detailNode.isTextual() ? detailNode.asText() : detailNode.toString();
            }
        } catch (Exception ignored) {
            // Fall through when upstream body is not JSON
        }
        return responseBody;
    }

    private boolean isTimeout(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof SocketTimeoutException || current instanceof HttpTimeoutException) {
                return true;
            }
            String message = current.getMessage();
            if (message != null && message.toLowerCase().contains("timed out")) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private void validateExtractedQuotation(AiExtractedQuotationResponse response) {
        if (response == null || response.getItems() == null) {
            throw new AiServiceException(
                    HttpStatus.BAD_GATEWAY,
                    "AI service returned an invalid quotation response: missing items");
        }
    }

    private void validateTranscription(AiVoiceTranscriptionResponse response) {
        if (response == null || response.getText() == null || response.getText().isBlank()) {
            throw new AiServiceException(
                    HttpStatus.BAD_GATEWAY,
                    "AI service returned an empty audio transcription");
        }
    }
}
