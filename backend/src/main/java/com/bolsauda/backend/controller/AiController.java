package com.bolsauda.backend.controller;

import com.bolsauda.backend.dto.request.AiApproveCreateRequest;
import com.bolsauda.backend.dto.request.AiConfirmedQuotationRequest;
import com.bolsauda.backend.dto.request.AiRecordCheckRequest;
import com.bolsauda.backend.dto.request.AiTextExtractionRequest;
import com.bolsauda.backend.dto.response.AiApproveCreateResponse;
import com.bolsauda.backend.dto.response.AiExtractedQuotationResponse;
import com.bolsauda.backend.dto.response.AiRecordCheckResponse;
import com.bolsauda.backend.dto.response.AiVoiceQuotationExtractionResponse;
import com.bolsauda.backend.dto.response.AiVoiceTranscriptionResponse;
import com.bolsauda.backend.dto.response.ApiResponse;
import com.bolsauda.backend.dto.response.QuotationResponse;
import com.bolsauda.backend.service.AiApprovalWorkflowService;
import com.bolsauda.backend.service.AiIntegrationService;
import com.bolsauda.backend.service.AiQuotationConfirmationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Authenticated REST endpoints for AI-assisted quotation extraction and voice transcription.
 * Extracted quotations are returned for user review and are never persisted without explicit confirmation.
 */
@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final AiIntegrationService aiIntegrationService;
    private final AiQuotationConfirmationService aiQuotationConfirmationService;
    private final AiApprovalWorkflowService aiApprovalWorkflowService;

    public AiController(
            AiIntegrationService aiIntegrationService,
            AiQuotationConfirmationService aiQuotationConfirmationService,
            AiApprovalWorkflowService aiApprovalWorkflowService) {
        this.aiIntegrationService = aiIntegrationService;
        this.aiQuotationConfirmationService = aiQuotationConfirmationService;
        this.aiApprovalWorkflowService = aiApprovalWorkflowService;
    }

    @PostMapping("/quotations/extract-text")
    public ResponseEntity<ApiResponse<AiExtractedQuotationResponse>> extractQuotationFromText(
            @Valid @RequestBody AiTextExtractionRequest request) {
        AiExtractedQuotationResponse response =
                aiIntegrationService.extractQuotationFromText(request.getQuotationText());
        return ResponseEntity.ok(
                ApiResponse.success("Quotation extracted from text successfully", response));
    }

    @PostMapping(value = "/quotations/extract-voice", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<AiVoiceQuotationExtractionResponse>> extractQuotationFromVoice(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "languageHint", required = false) String languageHint) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Audio file must not be empty");
        }
        AiVoiceQuotationExtractionResponse response =
                aiIntegrationService.extractQuotationFromVoice(file, languageHint);
        return ResponseEntity.ok(
                ApiResponse.success("Quotation extracted from voice successfully", response));
    }

    @PostMapping(value = "/voice/transcribe", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<AiVoiceTranscriptionResponse>> transcribeAudio(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "languageHint", required = false) String languageHint) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Audio file must not be empty");
        }
        AiVoiceTranscriptionResponse response =
                aiIntegrationService.transcribeAudio(file, languageHint);
        return ResponseEntity.ok(
                ApiResponse.success("Audio transcribed successfully", response));
    }

    @PostMapping("/quotations/confirm-submit")
    public ResponseEntity<ApiResponse<QuotationResponse>> confirmAndSaveQuotation(
            @Valid @RequestBody AiConfirmedQuotationRequest request) {
        QuotationResponse saved = aiQuotationConfirmationService.confirmAndSaveQuotation(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Quotation confirmed and saved successfully", saved));
    }

    @PostMapping("/quotations/check-records")
    public ResponseEntity<ApiResponse<AiRecordCheckResponse>> checkQuotationRecords(
            @Valid @RequestBody AiRecordCheckRequest request) {
        AiRecordCheckResponse response = aiApprovalWorkflowService.checkRecords(request);
        return ResponseEntity.ok(
                ApiResponse.success("Quotation records checked successfully", response));
    }

    @PostMapping("/quotations/approve-create")
    public ResponseEntity<ApiResponse<AiApproveCreateResponse>> approveAndCreateRecords(
            @Valid @RequestBody AiApproveCreateRequest request) {
        AiApproveCreateResponse response = aiApprovalWorkflowService.approveAndCreateRecords(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Approved records and quotation created successfully", response));
    }
}
