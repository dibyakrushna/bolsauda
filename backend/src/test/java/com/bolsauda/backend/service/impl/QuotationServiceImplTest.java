package com.bolsauda.backend.service.impl;

import com.bolsauda.backend.dto.request.QuotationCreateRequest;
import com.bolsauda.backend.dto.request.QuotationItemRequest;
import com.bolsauda.backend.dto.request.QuotationUpdateRequest;
import com.bolsauda.backend.dto.response.QuotationResponse;
import com.bolsauda.backend.entity.Business;
import com.bolsauda.backend.entity.Product;
import com.bolsauda.backend.entity.Quotation;
import com.bolsauda.backend.entity.QuotationItem;
import com.bolsauda.backend.entity.Supplier;
import com.bolsauda.backend.entity.User;
import com.bolsauda.backend.entity.enums.ProductUnit;
import com.bolsauda.backend.entity.enums.QuotationStatus;
import com.bolsauda.backend.exception.InactiveBusinessException;
import com.bolsauda.backend.exception.InvalidStatusTransitionException;
import com.bolsauda.backend.exception.ResourceNotFoundException;
import com.bolsauda.backend.repository.BusinessRepository;
import com.bolsauda.backend.repository.ProductRepository;
import com.bolsauda.backend.repository.QuotationRepository;
import com.bolsauda.backend.repository.SupplierRepository;
import com.bolsauda.backend.security.BusinessAccessService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class QuotationServiceImplTest {

    @Mock private QuotationRepository quotationRepository;
    @Mock private BusinessRepository businessRepository;
    @Mock private SupplierRepository supplierRepository;
    @Mock private ProductRepository productRepository;

    private QuotationServiceImpl service;
    private UUID authenticatedUserId;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        authenticatedUserId = UUID.randomUUID();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(authenticatedUserId, null, Collections.emptyList()));
        service = new QuotationServiceImpl(
                quotationRepository, new BusinessAccessService(businessRepository), supplierRepository, productRepository);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    // ── Creation ─────────────────────────────────────────────────────────────

    @Test
    void createsQuotationWithMultipleItems() {
        UUID businessId = UUID.randomUUID();
        UUID supplierId = UUID.randomUUID();
        UUID productId1 = UUID.randomUUID();
        UUID productId2 = UUID.randomUUID();
        Business business = business(businessId, true);
        Supplier supplier = supplier(supplierId, business);
        Product p1 = product(productId1, "Cement", business);
        Product p2 = product(productId2, "Sand", business);

        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business));
        when(supplierRepository.findByIdAndBusinessId(supplierId, businessId)).thenReturn(Optional.of(supplier));
        when(productRepository.findByIdAndBusinessId(productId1, businessId)).thenReturn(Optional.of(p1));
        when(productRepository.findByIdAndBusinessId(productId2, businessId)).thenReturn(Optional.of(p2));
        when(quotationRepository.save(any(Quotation.class))).thenAnswer(i -> persisted(i.getArgument(0)));

        QuotationCreateRequest req = createRequest(businessId, supplierId,
                List.of(itemRequest(productId1, "50", "340.00"), itemRequest(productId2, "10", "200.00")));
        QuotationResponse response = service.createQuotation(req);

        assertThat(response.getStatus()).isEqualTo(QuotationStatus.DRAFT);
        assertThat(response.getItems()).hasSize(2);
    }

    @Test
    void rejectsMissingBusiness() {
        UUID businessId = UUID.randomUUID();
        when(businessRepository.findById(businessId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.createQuotation(createRequest(businessId, UUID.randomUUID(), List.of())))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void rejectsInactiveBusiness() {
        UUID businessId = UUID.randomUUID();
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business(businessId, false)));
        assertThatThrownBy(() -> service.createQuotation(createRequest(businessId, UUID.randomUUID(), List.of())))
                .isInstanceOf(InactiveBusinessException.class);
    }

    @Test
    void rejectsSupplierFromAnotherBusiness() {
        UUID businessId = UUID.randomUUID();
        UUID supplierId = UUID.randomUUID();
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business(businessId, true)));
        when(supplierRepository.findByIdAndBusinessId(supplierId, businessId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.createQuotation(createRequest(businessId, supplierId, List.of())))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void rejectsProductFromAnotherBusiness() {
        UUID businessId = UUID.randomUUID();
        UUID supplierId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Business business = business(businessId, true);
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business));
        when(supplierRepository.findByIdAndBusinessId(supplierId, businessId))
                .thenReturn(Optional.of(supplier(supplierId, business)));
        when(productRepository.findByIdAndBusinessId(productId, businessId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createQuotation(
                createRequest(businessId, supplierId, List.of(itemRequest(productId, "1", "100")))))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void rejectsEmptyQuotationItems() {
        UUID businessId = UUID.randomUUID();
        assertThatThrownBy(() -> service.createQuotation(createRequest(businessId, UUID.randomUUID(), List.of())))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("At least one quotation item is required");
    }

    @Test
    void rejectsZeroOrNegativeQuantityAndNegativeUnitPrice() {
        UUID businessId = UUID.randomUUID();
        UUID supplierId = UUID.randomUUID();
        Business business = business(businessId, true);
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business));
        when(supplierRepository.findByIdAndBusinessId(supplierId, businessId)).thenReturn(Optional.of(supplier(supplierId, business)));
        QuotationItemRequest zeroQuantity = itemRequest(UUID.randomUUID(), "0", "100");
        QuotationItemRequest negativePrice = itemRequest(UUID.randomUUID(), "1", "-1");

        assertThatThrownBy(() -> service.createQuotation(createRequest(businessId, supplierId, List.of(zeroQuantity))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.createQuotation(createRequest(businessId, supplierId, List.of(negativePrice))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsDuplicateProductsInOneQuotation() {
        UUID businessId = UUID.randomUUID();
        UUID supplierId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Business business = business(businessId, true);
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business));
        when(supplierRepository.findByIdAndBusinessId(supplierId, businessId)).thenReturn(Optional.of(supplier(supplierId, business)));
        when(productRepository.findByIdAndBusinessId(productId, businessId)).thenReturn(Optional.of(product(productId, "Cement", business)));

        assertThatThrownBy(() -> service.createQuotation(createRequest(businessId, supplierId,
                List.of(itemRequest(productId, "1", "100"), itemRequest(productId, "2", "100")))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Duplicate product entries are not allowed in a quotation");
    }

    // ── Financial calculations ────────────────────────────────────────────────

    @Test
    void calculatesSubtotalCorrectly() {
        // 50 bags × ₹340 + 10 bags × ₹200 = ₹17,000 + ₹2,000 = ₹19,000
        UUID businessId = UUID.randomUUID();
        UUID supplierId = UUID.randomUUID();
        UUID p1Id = UUID.randomUUID();
        UUID p2Id = UUID.randomUUID();
        Business business = business(businessId, true);
        Supplier supplier = supplier(supplierId, business);
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business));
        when(supplierRepository.findByIdAndBusinessId(supplierId, businessId)).thenReturn(Optional.of(supplier));
        when(productRepository.findByIdAndBusinessId(p1Id, businessId))
                .thenReturn(Optional.of(product(p1Id, "Cement", business)));
        when(productRepository.findByIdAndBusinessId(p2Id, businessId))
                .thenReturn(Optional.of(product(p2Id, "Sand", business)));
        when(quotationRepository.save(any())).thenAnswer(i -> persisted(i.getArgument(0)));

        QuotationCreateRequest req = createRequest(businessId, supplierId,
                List.of(itemRequest(p1Id, "50", "340.00"), itemRequest(p2Id, "10", "200.00")));
        req.setTransportCharge(new BigDecimal("500.00"));
        req.setOtherCharges(new BigDecimal("0.00"));
        req.setDiscountAmount(null);

        QuotationResponse response = service.createQuotation(req);

        assertThat(response.getSubtotal()).isEqualByComparingTo("19000.00");
        assertThat(response.getTotalAmount()).isEqualByComparingTo("19500.00"); // + 500 transport
        assertThat(response.isTotalAmountComplete()).isTrue();
    }

    @Test
    void unknownTransportChargeProducesIncompleteTotal() {
        UUID businessId = UUID.randomUUID();
        UUID supplierId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Business business = business(businessId, true);
        Supplier supplier = supplier(supplierId, business);
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business));
        when(supplierRepository.findByIdAndBusinessId(supplierId, businessId)).thenReturn(Optional.of(supplier));
        when(productRepository.findByIdAndBusinessId(productId, businessId))
                .thenReturn(Optional.of(product(productId, "Cement", business)));
        when(quotationRepository.save(any())).thenAnswer(i -> persisted(i.getArgument(0)));

        QuotationCreateRequest req = createRequest(businessId, supplierId,
                List.of(itemRequest(productId, "10", "340.00")));
        req.setTransportCharge(null); // unknown
        req.setOtherCharges(new BigDecimal("0.00"));

        QuotationResponse response = service.createQuotation(req);

        assertThat(response.getSubtotal()).isEqualByComparingTo("3400.00");
        assertThat(response.getTotalAmount()).isNull();
        assertThat(response.isTotalAmountComplete()).isFalse();
    }

    @Test
    void unknownOtherChargesProducesIncompleteTotal() {
        UUID businessId = UUID.randomUUID();
        UUID supplierId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Business business = business(businessId, true);
        Supplier supplier = supplier(supplierId, business);
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business));
        when(supplierRepository.findByIdAndBusinessId(supplierId, businessId)).thenReturn(Optional.of(supplier));
        when(productRepository.findByIdAndBusinessId(productId, businessId))
                .thenReturn(Optional.of(product(productId, "Cement", business)));
        when(quotationRepository.save(any())).thenAnswer(i -> persisted(i.getArgument(0)));

        QuotationCreateRequest req = createRequest(businessId, supplierId,
                List.of(itemRequest(productId, "10", "340.00")));
        req.setTransportCharge(new BigDecimal("500.00"));
        req.setOtherCharges(null); // unknown

        QuotationResponse response = service.createQuotation(req);

        assertThat(response.getTotalAmount()).isNull();
        assertThat(response.isTotalAmountComplete()).isFalse();
    }

    // ── Status transitions ────────────────────────────────────────────────────

    @Test
    void confirmsDraftQuotation() {
        UUID businessId = UUID.randomUUID();
        UUID quotationId = UUID.randomUUID();
        Quotation q = quotation(quotationId, businessId, QuotationStatus.DRAFT);
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(q.getBusiness()));
        when(quotationRepository.findByIdAndBusinessIdWithItems(quotationId, businessId)).thenReturn(Optional.of(q));
        when(quotationRepository.save(q)).thenReturn(q);

        QuotationResponse response = service.confirmQuotation(quotationId, businessId);
        assertThat(response.getStatus()).isEqualTo(QuotationStatus.CONFIRMED);
    }

    @Test
    void rejectsConfirmingNonDraftQuotation() {
        UUID businessId = UUID.randomUUID();
        UUID quotationId = UUID.randomUUID();
        Quotation q = quotation(quotationId, businessId, QuotationStatus.CONFIRMED);
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(q.getBusiness()));
        when(quotationRepository.findByIdAndBusinessIdWithItems(quotationId, businessId)).thenReturn(Optional.of(q));

        assertThatThrownBy(() -> service.confirmQuotation(quotationId, businessId))
                .isInstanceOf(InvalidStatusTransitionException.class);
    }

    @Test
    void preventsUpdatingNonDraftQuotation() {
        UUID businessId = UUID.randomUUID();
        UUID quotationId = UUID.randomUUID();
        Quotation q = quotation(quotationId, businessId, QuotationStatus.REJECTED);
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(q.getBusiness()));
        when(quotationRepository.findByIdAndBusinessIdWithItems(quotationId, businessId)).thenReturn(Optional.of(q));

        assertThatThrownBy(() -> service.updateQuotation(quotationId, businessId, new QuotationUpdateRequest()))
                .isInstanceOf(InvalidStatusTransitionException.class);
    }

    @Test
    void updatesDraftQuotation() {
        UUID businessId = UUID.randomUUID();
        UUID quotationId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Business business = business(businessId, true);
        Quotation quotation = quotation(quotationId, businessId, QuotationStatus.DRAFT);
        Product product = product(productId, "Cement", business);
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business));
        when(quotationRepository.findByIdAndBusinessIdWithItems(quotationId, businessId)).thenReturn(Optional.of(quotation));
        when(productRepository.findByIdAndBusinessId(productId, businessId)).thenReturn(Optional.of(product));
        when(quotationRepository.save(quotation)).thenReturn(quotation);
        QuotationUpdateRequest update = new QuotationUpdateRequest();
        update.setQuotationDate(LocalDate.now());
        update.setItems(List.of(itemRequest(productId, "5", "200")));

        QuotationResponse response = service.updateQuotation(quotationId, businessId, update);

        assertThat(response.getItems()).hasSize(1);
        assertThat(response.getItems().getFirst().getProductId()).isEqualTo(productId);
    }

    @Test
    void doesNotExposeQuotationFromAnotherBusiness() {
        UUID quotationId = UUID.randomUUID();
        UUID requestedBusinessId = UUID.randomUUID();
        when(businessRepository.findById(requestedBusinessId)).thenReturn(Optional.of(business(requestedBusinessId, true)));
        when(quotationRepository.findByIdAndBusinessIdWithItems(quotationId, requestedBusinessId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getQuotationById(quotationId, requestedBusinessId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void rejectsUnauthorizedBusinessAccess() {
        UUID businessId = UUID.randomUUID();
        Business otherUsersBusiness = business(businessId, true, UUID.randomUUID());
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(otherUsersBusiness));

        assertThatThrownBy(() -> service.getQuotationsByBusiness(businessId))
                .isInstanceOf(AccessDeniedException.class);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private QuotationCreateRequest createRequest(UUID businessId, UUID supplierId, List<QuotationItemRequest> items) {
        QuotationCreateRequest r = new QuotationCreateRequest();
        r.setBusinessId(businessId);
        r.setSupplierId(supplierId);
        r.setQuotationDate(LocalDate.now());
        r.setItems(items);
        return r;
    }

    private QuotationItemRequest itemRequest(UUID productId, String qty, String price) {
        QuotationItemRequest r = new QuotationItemRequest();
        r.setProductId(productId);
        r.setQuantity(new BigDecimal(qty));
        r.setUnit(ProductUnit.BAG);
        r.setUnitPrice(new BigDecimal(price));
        return r;
    }

    private Business business(UUID id, boolean active) {
        return business(id, active, authenticatedUserId);
    }

    private Business business(UUID id, boolean active, UUID ownerId) {
        User owner = new User();
        owner.setId(ownerId);
        Business b = new Business();
        b.setId(id);
        b.setBusinessName("Asha Hardware");
        b.setActive(active);
        b.setOwner(owner);
        return b;
    }

    private Supplier supplier(UUID id, Business business) {
        Supplier s = new Supplier();
        s.setId(id);
        s.setBusiness(business);
        s.setSupplierName("Sharma Traders");
        s.setPhoneNumber("9876543210");
        s.setActive(true);
        return s;
    }

    private Product product(UUID id, String name, Business business) {
        Product p = new Product();
        p.setId(id);
        p.setBusiness(business);
        p.setProductName(name);
        p.setUnit(ProductUnit.BAG);
        p.setActive(true);
        return p;
    }

    private Quotation quotation(UUID id, UUID businessId, QuotationStatus status) {
        Business b = business(businessId, true);
        Supplier s = supplier(UUID.randomUUID(), b);
        Quotation q = new Quotation();
        q.setId(id);
        q.setBusiness(b);
        q.setSupplier(s);
        q.setQuotationDate(LocalDate.now());
        q.setStatus(status);
        q.setItems(new ArrayList<>());
        q.setCreatedAt(LocalDateTime.now());
        q.setUpdatedAt(LocalDateTime.now());
        return q;
    }

    private Quotation persisted(Quotation q) {
        if (q.getId() == null) q.setId(UUID.randomUUID());
        if (q.getCreatedAt() == null) {
            q.setCreatedAt(LocalDateTime.now());
            q.setUpdatedAt(LocalDateTime.now());
        }
        return q;
    }
}
