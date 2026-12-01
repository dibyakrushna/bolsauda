package com.bolsauda.backend.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bolsauda.backend.entity.Business;
import com.bolsauda.backend.entity.Product;
import com.bolsauda.backend.entity.Quotation;
import com.bolsauda.backend.entity.Supplier;
import com.bolsauda.backend.entity.User;
import com.bolsauda.backend.entity.enums.ProductUnit;
import com.bolsauda.backend.repository.BusinessRepository;
import com.bolsauda.backend.repository.ProductRepository;
import com.bolsauda.backend.repository.QuotationItemRepository;
import com.bolsauda.backend.repository.QuotationRepository;
import com.bolsauda.backend.repository.SupplierRepository;
import com.bolsauda.backend.repository.UserRepository;
import com.bolsauda.backend.security.JwtService;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:bolsauda_approval_it;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "bolsauda.jwt.secret=bolsauda-approval-test-secret-key-32bytes",
        "bolsauda.jwt.expiration-ms=3600000",
        "ai.service.base-url=http://localhost:8000"
})
class AiApprovalWorkflowIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private UserRepository userRepository;
    @Autowired private BusinessRepository businessRepository;
    @Autowired private SupplierRepository supplierRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private QuotationRepository quotationRepository;
    @Autowired private QuotationItemRepository quotationItemRepository;

    private User owner;
    private Business business;
    private String bearerToken;

    @BeforeEach
    void setUp() {
        quotationItemRepository.deleteAll();
        quotationRepository.deleteAll();
        productRepository.deleteAll();
        supplierRepository.deleteAll();
        businessRepository.deleteAll();
        userRepository.deleteAll();

        owner = new User();
        owner.setFullName("Buyer Owner");
        owner.setEmail("buyer@bolsauda.in");
        owner.setPhoneNumber("9000000001");
        owner.setPassword("hashed");
        owner.setActive(true);
        owner = userRepository.save(owner);

        business = new Business();
        business.setOwner(owner);
        business.setBusinessName("Shree Sai Hardware");
        business.setBusinessType("Hardware & Construction Materials");
        business.setActive(true);
        business = businessRepository.save(business);

        bearerToken = "Bearer " + jwtService.generateToken(owner.getId(), owner.getEmail());
    }

    @Test
    void checkRecordsDetectsNewExistingPossibleDuplicateAndMissingPhone() throws Exception {
        Supplier existingSup = new Supplier();
        existingSup.setBusiness(business);
        existingSup.setSupplierName("Ramesh Traders");
        existingSup.setPhoneNumber("9876543210");
        existingSup.setActive(true);
        existingSup = supplierRepository.save(existingSup);

        Product existingProd = new Product();
        existingProd.setBusiness(business);
        existingProd.setProductName("UltraTech Cement");
        existingProd.setCategory("Cement");
        existingProd.setSku("CEM-53");
        existingProd.setUnit(ProductUnit.BAG);
        existingProd.setActive(true);
        existingProd = productRepository.save(existingProd);

        String checkPayload = """
                {
                  "businessId": "%s",
                  "supplierName": "Ramesh Supplier Co",
                  "supplierPhone": "+91 98765-43210",
                  "enterpriseName": "Ramesh Building Materials",
                  "items": [
                    {
                      "productName": "Cement UltraTech (OPC 53 grade)",
                      "category": "Cement",
                      "sku": "cem-53",
                      "unit": "BAG",
                      "quantity": 100,
                      "unitPrice": 380
                    },
                    {
                      "productName": "River Sand",
                      "unit": "CUBIC_FEET",
                      "qualitySpecification": "First quality",
                      "quantity": 500,
                      "unitPrice": 55
                    },
                    {
                      "productName": "TMT Steel 12mm",
                      "sku": "CEM-53-OTHER",
                      "unit": "TON",
                      "quantity": 2,
                      "unitPrice": 58000
                    }
                  ]
                }
                """.formatted(business.getId());

        mockMvc.perform(post("/api/ai/quotations/check-records")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(checkPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.businessCheck.status").value("EXISTING"))
                .andExpect(jsonPath("$.data.supplierCheck.status").value("POSSIBLE_DUPLICATE"))
                .andExpect(jsonPath("$.data.supplierCheck.candidates[0].id").value(existingSup.getId().toString()))
                .andExpect(jsonPath("$.data.items[0].productCheck.status").value("POSSIBLE_DUPLICATE"))
                .andExpect(jsonPath("$.data.items[0].productCheck.candidates[0].id").value(existingProd.getId().toString()))
                .andExpect(jsonPath("$.data.items[1].productCheck.status").value("NEW"))
                .andExpect(jsonPath("$.data.items[2].productCheck.status").value("NEW"))
                .andExpect(jsonPath("$.data.canApproveAndCreate").value(false));

        // Missing supplier phone must report MISSING_INFO and never invent a phone number
        String missingPhonePayload = """
                {
                  "businessId": "%s",
                  "supplierName": "Brand New Supplier",
                  "supplierPhone": "",
                  "items": [
                    { "productName": "Red Bricks", "unit": "PIECE", "quantity": 1000, "unitPrice": 8 }
                  ]
                }
                """.formatted(business.getId());

        mockMvc.perform(post("/api/ai/quotations/check-records")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(missingPhonePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.supplierCheck.status").value("MISSING_INFO"))
                .andExpect(jsonPath("$.data.supplierCheck.missingFields[0]").value("Supplier phone number"))
                .andExpect(jsonPath("$.data.canApproveAndCreate").value(false));
    }

    @Test
    void approvesAndCreatesNewSupplierAndNewProductsWhileReusingExistingOnes() throws Exception {
        Product existingSteel = new Product();
        existingSteel.setBusiness(business);
        existingSteel.setProductName("TMT Steel 12mm");
        existingSteel.setUnit(ProductUnit.TON);
        existingSteel.setActive(true);
        existingSteel = productRepository.save(existingSteel);

        String approvePayload = """
                {
                  "approved": true,
                  "business": {
                    "action": "REUSE",
                    "existingBusinessId": "%s"
                  },
                  "supplier": {
                    "action": "CREATE",
                    "supplierName": "Ramesh Traders",
                    "proprietorName": "Ramesh Kumar",
                    "enterpriseName": "Ramesh Building Materials",
                    "phoneNumber": "9876543210"
                  },
                  "expectedDeliveryDate": "2026-12-05",
                  "transportCharge": 2500,
                  "paymentTerms": "Payment after delivery",
                  "items": [
                    {
                      "action": "CREATE",
                      "productName": "UltraTech Cement",
                      "brand": "UltraTech",
                      "qualitySpecification": "OPC 53 Grade",
                      "quantity": 100,
                      "unit": "BAG",
                      "unitPrice": 380
                    },
                    {
                      "action": "REUSE",
                      "existingProductId": "%s",
                      "brand": "Tata Tiscon",
                      "qualitySpecification": "Fe 500D",
                      "quantity": 2,
                      "unit": "TON",
                      "unitPrice": 58000
                    }
                  ]
                }
                """.formatted(business.getId(), existingSteel.getId());

        mockMvc.perform(post("/api/ai/quotations/approve-create")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(approvePayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.businessCreated").value(false))
                .andExpect(jsonPath("$.data.supplierCreated").value(true))
                .andExpect(jsonPath("$.data.createdProductIds.length()").value(1))
                .andExpect(jsonPath("$.data.reusedProductIds.length()").value(1))
                .andExpect(jsonPath("$.data.quotation.subtotal").value(154000.00))
                .andExpect(jsonPath("$.data.quotation.totalAmountComplete").value(false));

        assertEquals(1, supplierRepository.findByBusinessId(business.getId()).size());
        assertEquals(2, productRepository.findByBusinessId(business.getId()).size());
        List<Quotation> savedQuotes = quotationRepository.findByBusinessId(business.getId());
        assertEquals(1, savedQuotes.size());
        Quotation q = quotationRepository.findByIdAndBusinessIdWithItems(savedQuotes.get(0).getId(), business.getId()).orElseThrow();
        assertNull(q.getOtherCharges());
        assertFalse(q.getNotes() == null);
        assertTrue(q.getNotes().contains("Payment terms: Payment after delivery"));
        assertTrue(q.getItems().stream().anyMatch(i -> i.getNotes() != null && i.getNotes().contains("OPC 53 Grade")));
    }

    @Test
    void rejectsApprovalCancellationAndDuplicateCreationWithoutLeavingRecords() throws Exception {
        Supplier existingSup = new Supplier();
        existingSup.setBusiness(business);
        existingSup.setSupplierName("Shree Balaji Enterprises");
        existingSup.setPhoneNumber("9876543211");
        existingSup.setActive(true);
        supplierRepository.save(existingSup);

        // Cancelled / unapproved request must fail cleanly
        String unapprovedPayload = """
                {
                  "approved": false,
                  "business": { "action": "REUSE", "existingBusinessId": "%s" },
                  "supplier": { "action": "CREATE", "supplierName": "New Co", "phoneNumber": "9123456780" },
                  "items": [
                    { "action": "CREATE", "productName": "Sand", "quantity": 100, "unit": "CUBIC_FEET", "unitPrice": 50 }
                  ]
                }
                """.formatted(business.getId());

        mockMvc.perform(post("/api/ai/quotations/approve-create")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(unapprovedPayload))
                .andExpect(status().isBadRequest());

        assertEquals(1, supplierRepository.count());
        assertEquals(0, productRepository.count());
        assertEquals(0, quotationRepository.count());

        // Duplicate normalized phone creation rejected
        String dupPhonePayload = """
                {
                  "approved": true,
                  "business": { "action": "REUSE", "existingBusinessId": "%s" },
                  "supplier": { "action": "CREATE", "supplierName": "Another Supplier", "phoneNumber": "+91 98765-43211" },
                  "items": [
                    { "action": "CREATE", "productName": "Sand", "quantity": 100, "unit": "CUBIC_FEET", "unitPrice": 50 }
                  ]
                }
                """.formatted(business.getId());

        mockMvc.perform(post("/api/ai/quotations/approve-create")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(dupPhonePayload))
                .andExpect(status().isConflict());

        assertEquals(1, supplierRepository.count());
        assertEquals(0, productRepository.count());
        assertEquals(0, quotationRepository.count());
    }

    @Test
    void rollsBackNewlyCreatedBusinessSupplierAndProductsWhenQuotationCreationFails() throws Exception {
        // Attempt atomic create of NEW business + NEW supplier + 2 NEW products,
        // where expectedDeliveryDate (2025-01-01) precedes quotationDate (2026-12-01),
        // causing quotationService.createQuotation to throw IllegalArgumentException -> full rollback!
        String failingQuotationPayload = """
                {
                  "approved": true,
                  "business": {
                    "action": "CREATE",
                    "confirmedCreate": true,
                    "businessName": "Atomic Rollback Builders",
                    "businessType": "Construction"
                  },
                  "supplier": {
                    "action": "CREATE",
                    "supplierName": "Rollback Supplier",
                    "phoneNumber": "9811112222",
                    "enterpriseName": "Rollback Supplier Co"
                  },
                  "quotationDate": "2026-12-01",
                  "expectedDeliveryDate": "2025-01-01",
                  "items": [
                    {
                      "action": "CREATE",
                      "productName": "Rollback Cement",
                      "quantity": 10,
                      "unit": "BAG",
                      "unitPrice": 400
                    },
                    {
                      "action": "CREATE",
                      "productName": "Rollback Sand",
                      "quantity": 50,
                      "unit": "CUBIC_FEET",
                      "unitPrice": 55
                    }
                  ]
                }
                """;

        mockMvc.perform(post("/api/ai/quotations/approve-create")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(failingQuotationPayload))
                .andExpect(status().isBadRequest());

        // Verify ZERO partial records leaked from the rolled-back transaction!
        assertEquals(1, businessRepository.count(), "New buyer business must have rolled back");
        assertEquals(0, supplierRepository.count(), "New supplier must have rolled back");
        assertEquals(0, productRepository.count(), "New products must have rolled back");
        assertEquals(0, quotationRepository.count(), "Quotation must not exist");
        assertEquals(0, quotationItemRepository.count(), "Quotation items must not exist");
    }
}
