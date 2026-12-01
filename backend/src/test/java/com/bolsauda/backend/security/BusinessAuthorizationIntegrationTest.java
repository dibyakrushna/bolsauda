package com.bolsauda.backend.security;

import com.bolsauda.backend.config.SecurityConfig;
import com.bolsauda.backend.controller.BusinessController;
import com.bolsauda.backend.controller.ProductController;
import com.bolsauda.backend.controller.PurchaseController;
import com.bolsauda.backend.controller.QuotationComparisonController;
import com.bolsauda.backend.controller.QuotationController;
import com.bolsauda.backend.controller.SupplierController;
import com.bolsauda.backend.entity.Business;
import com.bolsauda.backend.entity.Product;
import com.bolsauda.backend.entity.User;
import com.bolsauda.backend.entity.enums.ProductUnit;
import com.bolsauda.backend.repository.BusinessRepository;
import com.bolsauda.backend.repository.ProductRepository;
import com.bolsauda.backend.repository.PurchaseRepository;
import com.bolsauda.backend.repository.QuotationRepository;
import com.bolsauda.backend.repository.SupplierRepository;
import com.bolsauda.backend.repository.UserRepository;
import com.bolsauda.backend.service.impl.BusinessServiceImpl;
import com.bolsauda.backend.service.impl.ProductServiceImpl;
import com.bolsauda.backend.service.impl.PurchaseServiceImpl;
import com.bolsauda.backend.service.impl.QuotationComparisonServiceImpl;
import com.bolsauda.backend.service.impl.QuotationServiceImpl;
import com.bolsauda.backend.service.impl.SupplierServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {
        BusinessController.class,
        SupplierController.class,
        ProductController.class,
        QuotationController.class,
        QuotationComparisonController.class,
        PurchaseController.class
})
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        JwtService.class,
        BusinessAccessService.class,
        BusinessServiceImpl.class,
        SupplierServiceImpl.class,
        ProductServiceImpl.class,
        QuotationServiceImpl.class,
        QuotationComparisonServiceImpl.class,
        PurchaseServiceImpl.class
})
@TestPropertySource(properties = {
        "bolsauda.jwt.secret=bolsauda-test-secret-key-at-least-32-bytes",
        "bolsauda.jwt.expiration-ms=3600000"
})
class BusinessAuthorizationIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;

    @MockitoBean private UserRepository userRepository;
    @MockitoBean private BusinessRepository businessRepository;
    @MockitoBean private SupplierRepository supplierRepository;
    @MockitoBean private ProductRepository productRepository;
    @MockitoBean private QuotationRepository quotationRepository;
    @MockitoBean private PurchaseRepository purchaseRepository;

    private UUID userAId;
    private UUID businessAId;
    private UUID businessBId;
    private UUID productAId;
    private UUID productBId;
    private String tokenA;

    @BeforeEach
    void setUp() {
        userAId = UUID.randomUUID();
        UUID userBId = UUID.randomUUID();
        businessAId = UUID.randomUUID();
        businessBId = UUID.randomUUID();
        productAId = UUID.randomUUID();
        productBId = UUID.randomUUID();

        User userA = user(userAId, "usera@bolsauda.in");
        User userB = user(userBId, "userb@bolsauda.in");
        Business businessA = business(businessAId, userA, "Asha Hardware");
        Business businessB = business(businessBId, userB, "Bharat Steels");

        Product productA = product(productAId, businessA, "Cement");

        when(userRepository.findById(userAId)).thenReturn(Optional.of(userA));
        when(businessRepository.findById(businessAId)).thenReturn(Optional.of(businessA));
        when(businessRepository.findById(businessBId)).thenReturn(Optional.of(businessB));
        when(supplierRepository.findByBusinessId(businessAId)).thenReturn(List.of());
        when(productRepository.findByBusinessId(businessAId)).thenReturn(List.of());
        when(productRepository.findByIdAndBusinessId(productAId, businessAId)).thenReturn(Optional.of(productA));
        when(quotationRepository.findByBusinessId(businessAId)).thenReturn(List.of());
        when(quotationRepository.findConfirmedByBusinessIdAndProductIdForComparison(businessAId, productAId))
                .thenReturn(List.of());
        when(purchaseRepository.findByBusinessId(businessAId)).thenReturn(List.of());

        tokenA = jwtService.generateToken(userAId, "usera@bolsauda.in");
    }

    @Test
    void userACanAccessOwnBusiness() throws Exception {
        mockMvc.perform(get("/api/businesses/{id}", businessAId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(businessAId.toString()));
    }

    @Test
    void userACannotAccessUserBBusiness() throws Exception {
        mockMvc.perform(get("/api/businesses/{id}", businessBId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isForbidden());
    }

    @Test
    void userACannotAccessUserBSuppliersOrProducts() throws Exception {
        mockMvc.perform(get("/api/suppliers")
                        .param("businessId", businessBId.toString())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/products")
                        .param("businessId", businessBId.toString())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isForbidden());
    }

    @Test
    void userACannotAccessUserBQuotationsOrComparisons() throws Exception {
        mockMvc.perform(get("/api/quotations")
                        .param("businessId", businessBId.toString())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/comparisons/products/{productId}", productBId)
                        .param("businessId", businessBId.toString())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isForbidden());
    }

    @Test
    void userACannotAccessUserBPurchases() throws Exception {
        mockMvc.perform(get("/api/purchases")
                        .param("businessId", businessBId.toString())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isForbidden());
    }

    @Test
    void requestsWithoutValidJwtAreRejected() throws Exception {
        mockMvc.perform(get("/api/businesses/{id}", businessAId))
                .andExpect(status().is4xxClientError());

        mockMvc.perform(get("/api/businesses/{id}", businessAId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void existingValidOperationsWorkForAuthorizedOwner() throws Exception {
        mockMvc.perform(get("/api/suppliers")
                        .param("businessId", businessAId.toString())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/products")
                        .param("businessId", businessAId.toString())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/quotations")
                        .param("businessId", businessAId.toString())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/comparisons/products/{productId}", productAId)
                        .param("businessId", businessAId.toString())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/purchases")
                        .param("businessId", businessAId.toString())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk());
    }

    private User user(UUID id, String email) {
        User u = new User();
        u.setId(id);
        u.setFullName("Owner");
        u.setEmail(email);
        u.setActive(true);
        return u;
    }

    private Business business(UUID id, User owner, String name) {
        Business b = new Business();
        b.setId(id);
        b.setBusinessName(name);
        b.setBusinessType("Hardware");
        b.setOwner(owner);
        b.setActive(true);
        b.setCreatedAt(LocalDateTime.now());
        b.setUpdatedAt(LocalDateTime.now());
        return b;
    }

    private Product product(UUID id, Business business, String name) {
        Product p = new Product();
        p.setId(id);
        p.setBusiness(business);
        p.setProductName(name);
        p.setUnit(ProductUnit.BAG);
        p.setActive(true);
        return p;
    }
}
