package com.bolsauda.backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bolsauda.backend.config.SecurityConfig;
import com.bolsauda.backend.dto.response.AiExtractedQuotationItemResponse;
import com.bolsauda.backend.dto.response.AiExtractedQuotationResponse;
import com.bolsauda.backend.dto.response.AiVoiceQuotationExtractionResponse;
import com.bolsauda.backend.dto.response.AiVoiceTranscriptionResponse;
import com.bolsauda.backend.dto.response.QuotationResponse;
import com.bolsauda.backend.entity.User;
import com.bolsauda.backend.entity.enums.ProductUnit;
import com.bolsauda.backend.entity.enums.QuotationStatus;
import com.bolsauda.backend.exception.AiServiceException;
import com.bolsauda.backend.exception.GlobalExceptionHandler;
import com.bolsauda.backend.repository.UserRepository;
import com.bolsauda.backend.security.JwtAuthenticationFilter;
import com.bolsauda.backend.security.JwtService;
import com.bolsauda.backend.service.AiApprovalWorkflowService;
import com.bolsauda.backend.service.AiIntegrationService;
import com.bolsauda.backend.service.AiQuotationConfirmationService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AiController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = {
        "bolsauda.jwt.secret=bolsauda-test-secret-key-at-least-32-bytes",
        "bolsauda.jwt.expiration-ms=3600000"
})
class AiControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private AiIntegrationService aiIntegrationService;

    @MockitoBean
    private AiQuotationConfirmationService aiQuotationConfirmationService;

    @MockitoBean
    private AiApprovalWorkflowService aiApprovalWorkflowService;

    @MockitoBean
    private UserRepository userRepository;

    @Test
    void rejectsUnauthenticatedRequestsToAiEndpoints() throws Exception {
        mockMvc.perform(post("/api/ai/quotations/extract-text")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quotationText\":\"50 bags cement\"}"))
                .andExpect(status().isForbidden());

        MockMultipartFile audio = new MockMultipartFile("file", "quote.wav", "audio/wav", "bytes".getBytes());
        mockMvc.perform(multipart("/api/ai/quotations/extract-voice").file(audio))
                .andExpect(status().isForbidden());

        mockMvc.perform(multipart("/api/ai/voice/transcribe").file(audio))
                .andExpect(status().isForbidden());

        verifyNoInteractions(aiIntegrationService);
    }

    @Test
    void extractQuotationFromTextReturnsStructuredResponseWhenAuthenticated() throws Exception {
        String token = validBearerToken();
        AiExtractedQuotationResponse extracted = sampleQuotation();
        when(aiIntegrationService.extractQuotationFromText("50 bags OPC 53 cement @ 395"))
                .thenReturn(extracted);

        mockMvc.perform(post("/api/ai/quotations/extract-text")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quotationText\":\"50 bags OPC 53 cement @ 395\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Quotation extracted from text successfully"))
                .andExpect(jsonPath("$.data.supplierName").value("Shree Ganesh Traders"))
                .andExpect(jsonPath("$.data.items[0].productName").value("OPC 53 Cement"))
                .andExpect(jsonPath("$.data.items[0].unit").value("BAG"))
                .andExpect(jsonPath("$.data.items[0].unitPrice").value(395.00));
    }

    @Test
    void extractQuotationFromTextRejectsBlankBody() throws Exception {
        String token = validBearerToken();

        mockMvc.perform(post("/api/ai/quotations/extract-text")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quotationText\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Validation failed"));

        verifyNoInteractions(aiIntegrationService);
    }

    @Test
    void extractQuotationFromVoiceAcceptsMultipartAudioAndReturnsStructuredResponse() throws Exception {
        String token = validBearerToken();
        AiVoiceTranscriptionResponse transcription = new AiVoiceTranscriptionResponse();
        transcription.setText("50 bags OPC 53 cement @ 395");
        transcription.setDetectedLanguage("en");
        transcription.setProvider("gemini");

        AiVoiceQuotationExtractionResponse voiceResponse = new AiVoiceQuotationExtractionResponse();
        voiceResponse.setTranscription(transcription);
        voiceResponse.setQuotation(sampleQuotation());
        voiceResponse.setWarnings(List.of("Expected delivery date not mentioned"));

        when(aiIntegrationService.extractQuotationFromVoice(any(), eq("en"))).thenReturn(voiceResponse);

        MockMultipartFile audio = new MockMultipartFile(
                "file",
                "quote.wav",
                "audio/wav",
                "fake-audio-bytes".getBytes());

        mockMvc.perform(multipart("/api/ai/quotations/extract-voice")
                        .file(audio)
                        .param("languageHint", "en")
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.transcription.text").value("50 bags OPC 53 cement @ 395"))
                .andExpect(jsonPath("$.data.quotation.supplierName").value("Shree Ganesh Traders"))
                .andExpect(jsonPath("$.data.warnings[0]").value("Expected delivery date not mentioned"));
    }

    @Test
    void transcribeAudioAcceptsMultipartAudioAndReturnsTranscription() throws Exception {
        String token = validBearerToken();
        AiVoiceTranscriptionResponse transcription = new AiVoiceTranscriptionResponse();
        transcription.setText("100 kg TMT bar 65 rupees");
        transcription.setDetectedLanguage("hi");
        transcription.setProvider("gemini");

        when(aiIntegrationService.transcribeAudio(any(), eq("hi"))).thenReturn(transcription);

        MockMultipartFile audio = new MockMultipartFile(
                "file",
                "voice.mp3",
                "audio/mpeg",
                "fake-mp3-bytes".getBytes());

        mockMvc.perform(multipart("/api/ai/voice/transcribe")
                        .file(audio)
                        .param("languageHint", "hi")
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.text").value("100 kg TMT bar 65 rupees"))
                .andExpect(jsonPath("$.data.detectedLanguage").value("hi"));
    }

    @Test
    void rejectsEmptyOrMissingMultipartAudio() throws Exception {
        String token = validBearerToken();
        MockMultipartFile emptyAudio = new MockMultipartFile("file", "empty.wav", "audio/wav", new byte[0]);

        mockMvc.perform(multipart("/api/ai/voice/transcribe")
                        .file(emptyAudio)
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        mockMvc.perform(multipart("/api/ai/quotations/extract-voice")
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        verifyNoInteractions(aiIntegrationService);
    }

    @Test
    void propagatesAiServiceExceptionStatusCodes() throws Exception {
        String token = validBearerToken();
        when(aiIntegrationService.extractQuotationFromText("50 bags cement"))
                .thenThrow(new AiServiceException(
                        HttpStatus.GATEWAY_TIMEOUT,
                        "AI service request timed out while attempting to extract quotation from text"));

        mockMvc.perform(post("/api/ai/quotations/extract-text")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quotationText\":\"50 bags cement\"}"))
                .andExpect(status().isGatewayTimeout())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(
                        "AI service request timed out while attempting to extract quotation from text"));
    }

    @Test
    void confirmSubmitRejectsUnconfirmedOrEmptyItemRequests() throws Exception {
        String token = validBearerToken();
        UUID businessId = UUID.randomUUID();
        UUID supplierId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        String unconfirmedJson = """
                {
                  "confirmed": false,
                  "businessId": "%s",
                  "supplierId": "%s",
                  "quotationDate": "2026-11-30",
                  "items": [
                    {
                      "productId": "%s",
                      "quantity": 50,
                      "unit": "BAG",
                      "unitPrice": 395.00
                    }
                  ]
                }
                """.formatted(businessId, supplierId, productId);

        mockMvc.perform(post("/api/ai/quotations/confirm-submit")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(unconfirmedJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Validation failed"));

        verifyNoInteractions(aiQuotationConfirmationService);
    }

    @Test
    void confirmSubmitSavesConfirmedQuotationAndReturnsCreatedResponse() throws Exception {
        String token = validBearerToken();
        UUID quotationId = UUID.randomUUID();
        UUID businessId = UUID.randomUUID();
        UUID supplierId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        QuotationResponse saved = new QuotationResponse();
        saved.setId(quotationId);
        saved.setBusinessId(businessId);
        saved.setSupplierId(supplierId);
        saved.setSubtotal(new BigDecimal("19750.00"));
        saved.setTotalAmount(new BigDecimal("19750.00"));
        saved.setTotalAmountComplete(true);
        saved.setStatus(QuotationStatus.DRAFT);

        when(aiQuotationConfirmationService.confirmAndSaveQuotation(any())).thenReturn(saved);

        String confirmedJson = """
                {
                  "confirmed": true,
                  "businessId": "%s",
                  "supplierId": "%s",
                  "quotationDate": "2026-11-30",
                  "items": [
                    {
                      "productId": "%s",
                      "quantity": 50,
                      "unit": "BAG",
                      "unitPrice": 395.00
                    }
                  ]
                }
                """.formatted(businessId, supplierId, productId);

        mockMvc.perform(post("/api/ai/quotations/confirm-submit")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(confirmedJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(quotationId.toString()))
                .andExpect(jsonPath("$.data.subtotal").value(19750.00))
                .andExpect(jsonPath("$.data.totalAmount").value(19750.00));
    }

    private String validBearerToken() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setEmail("ramesh@bolsauda.in");
        user.setFullName("Ramesh Patel");
        user.setActive(true);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        return "Bearer " + jwtService.generateToken(userId, user.getEmail());
    }

    private AiExtractedQuotationResponse sampleQuotation() {
        AiExtractedQuotationItemResponse item = new AiExtractedQuotationItemResponse();
        item.setProductName("OPC 53 Cement");
        item.setQuantity(new BigDecimal("50"));
        item.setUnit(ProductUnit.BAG);
        item.setUnitPrice(new BigDecimal("395.00"));

        AiExtractedQuotationResponse quotation = new AiExtractedQuotationResponse();
        quotation.setSupplierName("Shree Ganesh Traders");
        quotation.setQuotationDate(LocalDate.of(2026, 11, 30));
        quotation.setItems(List.of(item));
        quotation.setWarnings(List.of("Expected delivery date not mentioned"));
        return quotation;
    }
}
