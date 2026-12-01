package com.bolsauda.backend.integration;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bolsauda.backend.dto.response.AiExtractedQuotationItemResponse;
import com.bolsauda.backend.dto.response.AiExtractedQuotationResponse;
import com.bolsauda.backend.dto.response.AiMatchStatus;
import com.bolsauda.backend.dto.response.AiQuotationMatchResponse;
import com.bolsauda.backend.entity.Business;
import com.bolsauda.backend.entity.Product;
import com.bolsauda.backend.entity.Supplier;
import com.bolsauda.backend.entity.User;
import com.bolsauda.backend.entity.enums.ProductUnit;
import com.bolsauda.backend.repository.BusinessRepository;
import com.bolsauda.backend.repository.ProductRepository;
import com.bolsauda.backend.repository.QuotationRepository;
import com.bolsauda.backend.repository.SupplierRepository;
import com.bolsauda.backend.repository.UserRepository;
import com.bolsauda.backend.security.JwtService;
import com.bolsauda.backend.service.AiEntityMatchingService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * End-to-end Spring Boot integration tests for Java ↔ Python AI service communication,
 * JWT enforcement, business-scoped entity matching, and authoritative quotation confirmation.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:bolsauda_ai_it;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "bolsauda.jwt.secret=bolsauda-integration-test-secret-key-32bytes",
        "bolsauda.jwt.expiration-ms=3600000"
})
class AiPythonIntegrationTest {

    private static HttpServer mockPythonServer;
    private static int mockPythonPort;

    private static final AtomicReference<MockResponse> EXTRACT_TEXT_RESPONSE = new AtomicReference<>();
    private static final AtomicReference<MockResponse> EXTRACT_VOICE_RESPONSE = new AtomicReference<>();
    private static final AtomicReference<MockResponse> TRANSCRIBE_RESPONSE = new AtomicReference<>();
    private static final AtomicBoolean PYTHON_CALLED = new AtomicBoolean(false);
    private static final AtomicReference<String> LAST_PYTHON_CONTENT_TYPE = new AtomicReference<>();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BusinessRepository businessRepository;

    @Autowired
    private SupplierRepository supplierRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private QuotationRepository quotationRepository;

    @Autowired
    private AiEntityMatchingService aiEntityMatchingService;

    private User ownerA;
    private User ownerB;
    private Business businessA;
    private Business businessB;
    private Supplier supplierA1;
    private Supplier supplierA2;
    private Supplier supplierB;
    private Product productA1;
    private Product productA2;
    private Product productB;

    @BeforeAll
    static void startMockPythonServer() throws IOException {
        mockPythonServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        mockPythonPort = mockPythonServer.getAddress().getPort();

        mockPythonServer.createContext("/api/v1/quotations/extract-text", exchange ->
                handleMockRequest(exchange, EXTRACT_TEXT_RESPONSE.get()));
        mockPythonServer.createContext("/api/v1/quotations/extract-voice", exchange ->
                handleMockRequest(exchange, EXTRACT_VOICE_RESPONSE.get()));
        mockPythonServer.createContext("/api/v1/voice/transcribe", exchange ->
                handleMockRequest(exchange, TRANSCRIBE_RESPONSE.get()));

        mockPythonServer.start();
    }

    @AfterAll
    static void stopMockPythonServer() {
        SecurityContextHolder.clearContext();
        if (mockPythonServer != null) {
            mockPythonServer.stop(0);
        }
    }

    @DynamicPropertySource
    static void registerDynamicProperties(DynamicPropertyRegistry registry) {
        registry.add("ai.service.base-url", () -> "http://127.0.0.1:" + mockPythonPort);
        registry.add("ai.service.connect-timeout-ms", () -> 1000);
        registry.add("ai.service.response-timeout-ms", () -> 350);
    }

    @BeforeEach
    void setUpData() {
        SecurityContextHolder.clearContext();
        PYTHON_CALLED.set(false);
        LAST_PYTHON_CONTENT_TYPE.set(null);

        quotationRepository.deleteAll();
        productRepository.deleteAll();
        supplierRepository.deleteAll();
        businessRepository.deleteAll();
        userRepository.deleteAll();

        ownerA = createUser("owner.a@bolsauda.in", "Owner A");
        ownerB = createUser("owner.b@bolsauda.in", "Owner B");

        businessA = createBusiness(ownerA, "Ramesh Hardware");
        businessB = createBusiness(ownerB, "Suresh Steel");

        supplierA1 = createSupplier(businessA, "Shree Ganesh Traders", "9876543210");
        supplierA2 = createSupplier(businessA, "Shree Ganesh Enterprises", "9876543211");
        supplierB = createSupplier(businessB, "Other Business Supplier", "9876543212");

        productA1 = createProduct(businessA, "TMT Bar 10mm", ProductUnit.KG);
        productA2 = createProduct(businessA, "TMT Bar 12mm", ProductUnit.KG);
        productB = createProduct(businessB, "Other Business Cement", ProductUnit.BAG);
    }

    @Test
    void extractsQuotationFromTextViaMockPythonService() throws Exception {
        EXTRACT_TEXT_RESPONSE.set(MockResponse.ok("""
                {
                  "supplierName": "Shree Ganesh Traders",
                  "quotationNumber": "Q-1001",
                  "quotationDate": "2026-11-30",
                  "expectedDeliveryDate": null,
                  "transportCharge": 500.00,
                  "otherCharges": null,
                  "discountAmount": null,
                  "notes": "Valid for 7 days",
                  "items": [
                    {
                      "productName": "TMT Bar 10mm",
                      "quantity": 100,
                      "unit": "KG",
                      "unitPrice": 65.50
                    }
                  ],
                  "warnings": ["Other charges not specified"]
                }
                """));

        long beforeCount = quotationRepository.count();

        mockMvc.perform(post("/api/ai/quotations/extract-text")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(ownerA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quotationText\":\"100 kg TMT Bar 10mm @ 65.50, transport 500\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.supplierName").value("Shree Ganesh Traders"))
                .andExpect(jsonPath("$.data.transportCharge").value(500.00))
                .andExpect(jsonPath("$.data.otherCharges").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].productName").value("TMT Bar 10mm"))
                .andExpect(jsonPath("$.data.items[0].unit").value("KG"));

        assertTrue(PYTHON_CALLED.get());
        assertEquals(beforeCount, quotationRepository.count(), "Extraction must never save quotations");
    }

    @Test
    void extractsQuotationFromVoiceWithMultipartAudioViaMockPythonService() throws Exception {
        EXTRACT_VOICE_RESPONSE.set(MockResponse.ok("""
                {
                  "transcription": {
                    "text": "50 bags cement 390 rupees",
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
                        "productName": "Cement",
                        "quantity": 50,
                        "unit": "BAG",
                        "unitPrice": 390.00
                      }
                    ],
                    "warnings": ["Supplier name not mentioned"]
                  },
                  "warnings": ["Supplier name not mentioned"]
                }
                """));

        MockMultipartFile audio = new MockMultipartFile(
                "file", "quote.wav", "audio/wav", "fake-wav-audio".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/ai/quotations/extract-voice")
                        .file(audio)
                        .param("languageHint", "en")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(ownerA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.transcription.text").value("50 bags cement 390 rupees"))
                .andExpect(jsonPath("$.data.quotation.items[0].unit").value("BAG"))
                .andExpect(jsonPath("$.data.warnings[0]").value("Supplier name not mentioned"));

        assertTrue(PYTHON_CALLED.get());
        assertTrue(LAST_PYTHON_CONTENT_TYPE.get().startsWith("multipart/form-data"));
    }

    @Test
    void transcribesAudioViaMockPythonService() throws Exception {
        TRANSCRIBE_RESPONSE.set(MockResponse.ok("""
                {
                  "text": "100 kg TMT bar 65 rupees",
                  "detectedLanguage": "hi",
                  "provider": "gemini"
                }
                """));

        MockMultipartFile audio = new MockMultipartFile(
                "file", "voice.mp3", "audio/mpeg", "fake-mp3-audio".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/ai/voice/transcribe")
                        .file(audio)
                        .param("languageHint", "hi")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(ownerA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.text").value("100 kg TMT bar 65 rupees"))
                .andExpect(jsonPath("$.data.detectedLanguage").value("hi"));

        assertTrue(PYTHON_CALLED.get());
        assertTrue(LAST_PYTHON_CONTENT_TYPE.get().startsWith("multipart/form-data"));
    }

    @Test
    void returnsBadGatewayForInvalidAiResponseWithoutExposingPythonUrl() throws Exception {
        EXTRACT_TEXT_RESPONSE.set(MockResponse.ok("{invalid-json-from-python"));

        mockMvc.perform(post("/api/ai/quotations/extract-text")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(ownerA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quotationText\":\"50 bags cement\"}"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(content().string(not(containsString("127.0.0.1"))))
                .andExpect(content().string(not(containsString(String.valueOf(mockPythonPort)))));
    }

    @Test
    void returnsGatewayTimeoutWhenPythonServiceExceedsResponseTimeout() throws Exception {
        EXTRACT_TEXT_RESPONSE.set(MockResponse.delayedOk(750, "{\"items\":[]}"));

        mockMvc.perform(post("/api/ai/quotations/extract-text")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(ownerA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quotationText\":\"50 bags cement\"}"))
                .andExpect(status().isGatewayTimeout())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(content().string(not(containsString("127.0.0.1"))));
    }

    @Test
    void rejectsInvalidJwtAndNeverCallsPythonService() throws Exception {
        mockMvc.perform(post("/api/ai/quotations/extract-text")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt.token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quotationText\":\"50 bags cement\"}"))
                .andExpect(status().isUnauthorized());

        assertFalse(PYTHON_CALLED.get());
    }

    @Test
    void rejectsCrossBusinessMatchingAndQuotationSubmission() throws Exception {
        // 1. Cross-business entity matching via authenticated user A against business B
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(ownerA.getId(), null, List.of()));
        AiExtractedQuotationResponse extracted = new AiExtractedQuotationResponse();
        extracted.setSupplierName("Other Business Supplier");

        assertThrows(AccessDeniedException.class,
                () -> aiEntityMatchingService.matchQuotationEntities(businessB.getId(), extracted));

        // 2. Cross-business confirm-submit with business B owned by owner B
        long beforeCount = quotationRepository.count();
        String crossBusinessPayload = """
                {
                  "confirmed": true,
                  "businessId": "%s",
                  "supplierId": "%s",
                  "quotationDate": "2026-11-30",
                  "items": [
                    {
                      "productId": "%s",
                      "quantity": 10,
                      "unit": "BAG",
                      "unitPrice": 400.00
                    }
                  ]
                }
                """.formatted(businessB.getId(), supplierB.getId(), productB.getId());

        mockMvc.perform(post("/api/ai/quotations/confirm-submit")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(ownerA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(crossBusinessPayload))
                .andExpect(status().isForbidden());

        // 3. Business A with Supplier B belonging to Business B
        String crossSupplierPayload = """
                {
                  "confirmed": true,
                  "businessId": "%s",
                  "supplierId": "%s",
                  "quotationDate": "2026-11-30",
                  "items": [
                    {
                      "productId": "%s",
                      "quantity": 10,
                      "unit": "KG",
                      "unitPrice": 65.00
                    }
                  ]
                }
                """.formatted(businessA.getId(), supplierB.getId(), productA1.getId());

        mockMvc.perform(post("/api/ai/quotations/confirm-submit")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(ownerA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(crossSupplierPayload))
                .andExpect(status().isNotFound());

        assertEquals(beforeCount, quotationRepository.count());
    }

    @Test
    void marksAmbiguousSupplierAndProductMatchingForManualSelection() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(ownerA.getId(), null, List.of()));

        AiExtractedQuotationItemResponse item = new AiExtractedQuotationItemResponse();
        item.setProductName("TMT Bar");
        item.setQuantity(new BigDecimal("100"));
        item.setUnit(ProductUnit.KG);
        item.setUnitPrice(new BigDecimal("65.00"));

        AiExtractedQuotationResponse extracted = new AiExtractedQuotationResponse();
        extracted.setSupplierName("Shree Ganesh");
        extracted.setItems(List.of(item));

        AiQuotationMatchResponse matchResult =
                aiEntityMatchingService.matchQuotationEntities(businessA.getId(), extracted);

        assertEquals(AiMatchStatus.AMBIGUOUS, matchResult.getSupplierMatch().getStatus());
        assertNull(matchResult.getSupplierMatch().getMatchedId());
        assertTrue(matchResult.getSupplierMatch().isRequiresManualSelection());
        assertEquals(2, matchResult.getSupplierMatch().getCandidates().size());

        assertEquals(AiMatchStatus.AMBIGUOUS, matchResult.getItems().get(0).getProductMatch().getStatus());
        assertNull(matchResult.getItems().get(0).getProductMatch().getMatchedId());
        assertTrue(matchResult.getItems().get(0).getProductMatch().isRequiresManualSelection());
        assertEquals(2, matchResult.getItems().get(0).getProductMatch().getCandidates().size());

        assertTrue(matchResult.isRequiresManualSelection());
        assertEquals(2, supplierRepository.findByBusinessId(businessA.getId()).size());
        assertEquals(2, productRepository.findByBusinessId(businessA.getId()).size());
    }

    @Test
    void unconfirmedQuotationIsNeverSaved() throws Exception {
        long beforeCount = quotationRepository.count();

        String unconfirmedPayload = """
                {
                  "confirmed": false,
                  "businessId": "%s",
                  "supplierId": "%s",
                  "quotationDate": "2026-11-30",
                  "items": [
                    {
                      "productId": "%s",
                      "quantity": 50,
                      "unit": "KG",
                      "unitPrice": 65.00
                    }
                  ]
                }
                """.formatted(businessA.getId(), supplierA1.getId(), productA1.getId());

        mockMvc.perform(post("/api/ai/quotations/confirm-submit")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(ownerA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(unconfirmedPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        assertEquals(beforeCount, quotationRepository.count());
    }

    @Test
    void savesConfirmedQuotationAndKeepsBackendFinancialCalculationsAuthoritative() throws Exception {
        long beforeCount = quotationRepository.count();

        // Client sends spoofed AI subtotal/totalAmount, which must be completely ignored.
        // Authoritative backend calculation:
        // lineTotal = 50 * 65.50 = 3275.00
        // subtotal = 3275.00
        // totalAmount = 3275.00 + 500.00 + 100.00 - 75.00 = 3800.00
        String confirmedPayload = """
                {
                  "confirmed": true,
                  "businessId": "%s",
                  "supplierId": "%s",
                  "quotationNumber": "Q-FINAL-1",
                  "quotationDate": "2026-11-30",
                  "transportCharge": 500.00,
                  "otherCharges": 100.00,
                  "discountAmount": 75.00,
                  "subtotal": 1.00,
                  "totalAmount": 1.00,
                  "items": [
                    {
                      "productId": "%s",
                      "quantity": 50,
                      "unit": "KG",
                      "unitPrice": 65.50
                    }
                  ]
                }
                """.formatted(businessA.getId(), supplierA1.getId(), productA1.getId());

        mockMvc.perform(post("/api/ai/quotations/confirm-submit")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(ownerA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(confirmedPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.quotationNumber").value("Q-FINAL-1"))
                .andExpect(jsonPath("$.data.subtotal").value(3275.00))
                .andExpect(jsonPath("$.data.totalAmount").value(3800.00))
                .andExpect(jsonPath("$.data.totalAmountComplete").value(true))
                .andExpect(jsonPath("$.data.items[0].lineTotal").value(3275.00));

        assertEquals(beforeCount + 1, quotationRepository.count());
    }

    private static void handleMockRequest(HttpExchange exchange, MockResponse mockResponse) throws IOException {
        PYTHON_CALLED.set(true);
        LAST_PYTHON_CONTENT_TYPE.set(exchange.getRequestHeaders().getFirst("Content-Type"));
        exchange.getRequestBody().readAllBytes();

        MockResponse response = mockResponse != null ? mockResponse : MockResponse.ok("{}");
        if (response.delayMs() > 0) {
            try {
                Thread.sleep(response.delayMs());
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        }

        byte[] bytes = response.body().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(response.status(), bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private String bearerToken(User user) {
        return "Bearer " + jwtService.generateToken(user.getId(), user.getEmail());
    }

    private User createUser(String email, String fullName) {
        User user = new User();
        user.setEmail(email);
        user.setFullName(fullName);
        user.setPassword("hashed-password");
        user.setActive(true);
        return userRepository.save(user);
    }

    private Business createBusiness(User owner, String name) {
        Business business = new Business();
        business.setOwner(owner);
        business.setBusinessName(name);
        business.setBusinessType("Hardware");
        business.setActive(true);
        return businessRepository.save(business);
    }

    private Supplier createSupplier(Business business, String name, String phone) {
        Supplier supplier = new Supplier();
        supplier.setBusiness(business);
        supplier.setSupplierName(name);
        supplier.setPhoneNumber(phone);
        supplier.setActive(true);
        return supplierRepository.save(supplier);
    }

    private Product createProduct(Business business, String name, ProductUnit unit) {
        Product product = new Product();
        product.setBusiness(business);
        product.setProductName(name);
        product.setUnit(unit);
        product.setActive(true);
        return productRepository.save(product);
    }

    private record MockResponse(int status, String body, long delayMs) {
        static MockResponse ok(String body) {
            return new MockResponse(200, body, 0);
        }

        static MockResponse delayedOk(long delayMs, String body) {
            return new MockResponse(200, body, delayMs);
        }
    }
}
