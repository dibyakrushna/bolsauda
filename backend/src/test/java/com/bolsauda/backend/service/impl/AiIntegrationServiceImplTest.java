package com.bolsauda.backend.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.bolsauda.backend.dto.response.AiExtractedQuotationResponse;
import com.bolsauda.backend.dto.response.AiVoiceQuotationExtractionResponse;
import com.bolsauda.backend.dto.response.AiVoiceTranscriptionResponse;
import com.bolsauda.backend.entity.enums.ProductUnit;
import com.bolsauda.backend.exception.AiServiceException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.math.BigDecimal;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

class AiIntegrationServiceImplTest {

    private static final String BASE_URL = "http://ai-service.test";

    private MockRestServiceServer mockServer;
    private AiIntegrationServiceImpl service;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        RestClient.Builder builder = RestClient.builder()
                .baseUrl(BASE_URL)
                .messageConverters(converters -> converters.stream()
                        .filter(MappingJackson2HttpMessageConverter.class::isInstance)
                        .map(MappingJackson2HttpMessageConverter.class::cast)
                        .forEach(converter -> converter.setObjectMapper(objectMapper)));

        mockServer = MockRestServiceServer.bindTo(builder).build();
        service = new AiIntegrationServiceImpl(builder.build(), objectMapper);
    }

    @Test
    void extractQuotationFromTextReturnsDeserializedResponse() {
        String responseJson = """
                {
                  "supplierName": "Shree Ganesh Traders",
                  "quotationNumber": "Q-101",
                  "quotationDate": "2026-11-30",
                  "expectedDeliveryDate": null,
                  "transportCharge": 500.00,
                  "otherCharges": null,
                  "discountAmount": null,
                  "notes": "Prices valid for 7 days",
                  "items": [
                    {
                      "productName": "OPC 53 Cement",
                      "quantity": 50,
                      "unit": "BAG",
                      "unitPrice": 395.50
                    }
                  ],
                  "warnings": ["Expected delivery date not mentioned"]
                }
                """;

        mockServer.expect(requestTo(BASE_URL + "/api/v1/quotations/extract-text"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.quotationText").value("50 bags OPC 53 cement @ 395.50"))
                .andRespond(withSuccess(responseJson, MediaType.APPLICATION_JSON));

        AiExtractedQuotationResponse result = service.extractQuotationFromText("50 bags OPC 53 cement @ 395.50");

        assertEquals("Shree Ganesh Traders", result.getSupplierName());
        assertEquals("Q-101", result.getQuotationNumber());
        assertEquals(LocalDate.of(2026, 11, 30), result.getQuotationDate());
        assertNull(result.getExpectedDeliveryDate());
        assertEquals(new BigDecimal("500.00"), result.getTransportCharge());
        assertNull(result.getOtherCharges());
        assertEquals(1, result.getItems().size());
        assertEquals("OPC 53 Cement", result.getItems().get(0).getProductName());
        assertEquals(new BigDecimal("50"), result.getItems().get(0).getQuantity());
        assertEquals(ProductUnit.BAG, result.getItems().get(0).getUnit());
        assertEquals(new BigDecimal("395.50"), result.getItems().get(0).getUnitPrice());
        assertEquals(1, result.getWarnings().size());
        mockServer.verify();
    }

    @Test
    void transcribeAudioUploadsMultipartAndReturnsTranscription() {
        String responseJson = """
                {
                  "text": "50 bag cement 390 rupees",
                  "detectedLanguage": "en",
                  "provider": "gemini"
                }
                """;

        mockServer.expect(requestTo(BASE_URL + "/api/v1/voice/transcribe"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(request -> {
                    String contentType = request.getHeaders().getContentType().toString();
                    if (!contentType.startsWith(MediaType.MULTIPART_FORM_DATA_VALUE)) {
                        throw new AssertionError("Expected multipart/form-data, got " + contentType);
                    }
                })
                .andRespond(withSuccess(responseJson, MediaType.APPLICATION_JSON));

        MockMultipartFile audio = new MockMultipartFile(
                "file",
                "quote.wav",
                "audio/wav",
                "fake-audio-bytes".getBytes());

        AiVoiceTranscriptionResponse result = service.transcribeAudio(audio, "en");

        assertEquals("50 bag cement 390 rupees", result.getText());
        assertEquals("en", result.getDetectedLanguage());
        assertEquals("gemini", result.getProvider());
        mockServer.verify();
    }

    @Test
    void extractQuotationFromVoiceUploadsMultipartAndReturnsCombinedResponse() {
        String responseJson = """
                {
                  "transcription": {
                    "text": "100 kg TMT bar 65 rupees per kg",
                    "detectedLanguage": "en",
                    "provider": "gemini"
                  },
                  "quotation": {
                    "supplierName": null,
                    "quotationNumber": null,
                    "quotationDate": null,
                    "expectedDeliveryDate": null,
                    "transportCharge": null,
                    "otherCharges": null,
                    "discountAmount": null,
                    "notes": null,
                    "items": [
                      {
                        "productName": "TMT Bar",
                        "quantity": 100,
                        "unit": "KG",
                        "unitPrice": 65
                      }
                    ],
                    "warnings": ["Supplier name not mentioned"]
                  },
                  "warnings": ["Supplier name not mentioned"]
                }
                """;

        mockServer.expect(requestTo(BASE_URL + "/api/v1/quotations/extract-voice"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(responseJson, MediaType.APPLICATION_JSON));

        MockMultipartFile audio = new MockMultipartFile(
                "file",
                "voice.mp3",
                "audio/mpeg",
                "fake-mp3-bytes".getBytes());

        AiVoiceQuotationExtractionResponse result = service.extractQuotationFromVoice(audio);

        assertNotNull(result.getTranscription());
        assertEquals("100 kg TMT bar 65 rupees per kg", result.getTranscription().getText());
        assertNotNull(result.getQuotation());
        assertNull(result.getQuotation().getSupplierName());
        assertEquals(ProductUnit.KG, result.getQuotation().getItems().get(0).getUnit());
        assertEquals(1, result.getWarnings().size());
        mockServer.verify();
    }

    @Test
    void rejectsBlankTextAndEmptyAudioBeforeCallingAiService() {
        assertThrows(IllegalArgumentException.class, () -> service.extractQuotationFromText("   "));

        MockMultipartFile emptyAudio = new MockMultipartFile("file", "empty.wav", "audio/wav", new byte[0]);
        assertThrows(IllegalArgumentException.class, () -> service.transcribeAudio(emptyAudio));
        assertThrows(IllegalArgumentException.class, () -> service.extractQuotationFromVoice(null));
    }

    @Test
    void mapsTimeoutToGatewayTimeoutAiServiceException() {
        mockServer.expect(requestTo(BASE_URL + "/api/v1/quotations/extract-text"))
                .andRespond(request -> {
                    throw new ResourceAccessException("Read timed out", new SocketTimeoutException("Read timed out"));
                });

        AiServiceException ex = assertThrows(
                AiServiceException.class,
                () -> service.extractQuotationFromText("50 bags cement"));

        assertEquals(HttpStatus.GATEWAY_TIMEOUT, ex.getStatus());
        mockServer.verify();
    }

    @Test
    void mapsConnectionFailureToServiceUnavailableAiServiceException() {
        mockServer.expect(requestTo(BASE_URL + "/api/v1/quotations/extract-text"))
                .andRespond(request -> {
                    throw new ResourceAccessException("Connection refused", new ConnectException("Connection refused"));
                });

        AiServiceException ex = assertThrows(
                AiServiceException.class,
                () -> service.extractQuotationFromText("50 bags cement"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
        mockServer.verify();
    }

    @Test
    void mapsUpstream400DetailToBadRequestAiServiceException() {
        mockServer.expect(requestTo(BASE_URL + "/api/v1/voice/transcribe"))
                .andRespond(withBadRequest()
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"detail\":\"Unsupported audio format.\"}"));

        MockMultipartFile audio = new MockMultipartFile("file", "bad.txt", "text/plain", "hello".getBytes());

        AiServiceException ex = assertThrows(
                AiServiceException.class,
                () -> service.transcribeAudio(audio));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertEquals("Unsupported audio format.", ex.getMessage());
        mockServer.verify();
    }

    @Test
    void mapsUpstream5xxToBadGatewayAiServiceException() {
        mockServer.expect(requestTo(BASE_URL + "/api/v1/quotations/extract-text"))
                .andRespond(withServerError()
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"detail\":\"AI provider failed\"}"));

        AiServiceException ex = assertThrows(
                AiServiceException.class,
                () -> service.extractQuotationFromText("50 bags cement"));

        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatus());
        mockServer.verify();
    }

    @Test
    void mapsInvalidJsonResponseToBadGatewayAiServiceException() {
        mockServer.expect(requestTo(BASE_URL + "/api/v1/quotations/extract-text"))
                .andRespond(withSuccess("{not-valid-json", MediaType.APPLICATION_JSON));

        AiServiceException ex = assertThrows(
                AiServiceException.class,
                () -> service.extractQuotationFromText("50 bags cement"));

        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatus());
        mockServer.verify();
    }

    @Test
    void mapsMissingItemsInQuotationResponseToBadGatewayAiServiceException() {
        mockServer.expect(requestTo(BASE_URL + "/api/v1/quotations/extract-text"))
                .andRespond(withSuccess("{\"supplierName\":\"ABC\"}", MediaType.APPLICATION_JSON));

        AiServiceException ex = assertThrows(
                AiServiceException.class,
                () -> service.extractQuotationFromText("50 bags cement"));

        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatus());
        mockServer.verify();
    }
}
