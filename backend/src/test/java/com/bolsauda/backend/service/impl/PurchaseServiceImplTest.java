package com.bolsauda.backend.service.impl;

import com.bolsauda.backend.dto.request.PurchaseCreateRequest;
import com.bolsauda.backend.dto.request.PurchaseItemRequest;
import com.bolsauda.backend.dto.request.PurchaseUpdateRequest;
import com.bolsauda.backend.dto.response.PurchaseResponse;
import com.bolsauda.backend.entity.Business;
import com.bolsauda.backend.entity.Product;
import com.bolsauda.backend.entity.Purchase;
import com.bolsauda.backend.entity.Quotation;
import com.bolsauda.backend.entity.Supplier;
import com.bolsauda.backend.entity.User;
import com.bolsauda.backend.entity.enums.ProductUnit;
import com.bolsauda.backend.entity.enums.PurchaseStatus;
import com.bolsauda.backend.exception.InvalidStatusTransitionException;
import com.bolsauda.backend.exception.ResourceNotFoundException;
import com.bolsauda.backend.repository.BusinessRepository;
import com.bolsauda.backend.repository.ProductRepository;
import com.bolsauda.backend.repository.PurchaseRepository;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PurchaseServiceImplTest {

    @Mock private PurchaseRepository purchaseRepository;
    @Mock private BusinessRepository businessRepository;
    @Mock private SupplierRepository supplierRepository;
    @Mock private ProductRepository productRepository;
    @Mock private QuotationRepository quotationRepository;

    private PurchaseServiceImpl service;
    private UUID authenticatedUserId;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        authenticatedUserId = UUID.randomUUID();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(authenticatedUserId, null, Collections.emptyList()));
        service = new PurchaseServiceImpl(
                purchaseRepository,
                new BusinessAccessService(businessRepository),
                supplierRepository,
                productRepository,
                quotationRepository);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createsPurchaseSuccessfully() {
        UUID businessId = UUID.randomUUID();
        UUID supplierId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Business business = business(businessId, true);
        Supplier supplier = supplier(supplierId, business);
        Product product = product(productId, "Cement", business);

        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business));
        when(supplierRepository.findByIdAndBusinessId(supplierId, businessId)).thenReturn(Optional.of(supplier));
        when(productRepository.findByIdAndBusinessId(productId, businessId)).thenReturn(Optional.of(product));
        when(purchaseRepository.save(any(Purchase.class))).thenAnswer(i -> persisted(i.getArgument(0)));

        PurchaseCreateRequest request = createRequest(
                businessId,
                supplierId,
                List.of(itemRequest(productId, "50", "340.00")));
        PurchaseResponse response = service.createPurchase(request);

        assertThat(response.getId()).isNotNull();
        assertThat(response.getStatus()).isEqualTo(PurchaseStatus.PENDING);
        assertThat(response.getItems()).hasSize(1);
        assertThat(response.getTotalAmount()).isEqualByComparingTo("17000.00");
        verify(purchaseRepository).save(any(Purchase.class));
    }

    @Test
    void rejectsSupplierFromAnotherBusiness() {
        UUID businessId = UUID.randomUUID();
        UUID supplierId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Business business = business(businessId, true);

        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business));
        when(supplierRepository.findByIdAndBusinessId(supplierId, businessId)).thenReturn(Optional.empty());

        PurchaseCreateRequest request = createRequest(
                businessId,
                supplierId,
                List.of(itemRequest(productId, "10", "100.00")));

        assertThatThrownBy(() -> service.createPurchase(request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void rejectsProductFromAnotherBusiness() {
        UUID businessId = UUID.randomUUID();
        UUID supplierId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Business business = business(businessId, true);
        Supplier supplier = supplier(supplierId, business);

        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business));
        when(supplierRepository.findByIdAndBusinessId(supplierId, businessId)).thenReturn(Optional.of(supplier));
        when(productRepository.findByIdAndBusinessId(productId, businessId)).thenReturn(Optional.empty());

        PurchaseCreateRequest request = createRequest(
                businessId,
                supplierId,
                List.of(itemRequest(productId, "10", "100.00")));

        assertThatThrownBy(() -> service.createPurchase(request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void rejectsInvalidQuotationRelationship() {
        UUID businessId = UUID.randomUUID();
        UUID supplierId = UUID.randomUUID();
        UUID otherSupplierId = UUID.randomUUID();
        UUID quotationId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Business business = business(businessId, true);
        Supplier supplier = supplier(supplierId, business);
        Supplier otherSupplier = supplier(otherSupplierId, business);

        Quotation quotation = new Quotation();
        quotation.setId(quotationId);
        quotation.setBusiness(business);
        quotation.setSupplier(otherSupplier);

        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business));
        when(supplierRepository.findByIdAndBusinessId(supplierId, businessId)).thenReturn(Optional.of(supplier));
        when(quotationRepository.findByIdAndBusinessIdWithItems(quotationId, businessId))
                .thenReturn(Optional.of(quotation));

        PurchaseCreateRequest request = createRequest(
                businessId,
                supplierId,
                List.of(itemRequest(productId, "10", "100.00")));
        request.setQuotationId(quotationId);

        assertThatThrownBy(() -> service.createPurchase(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("supplier");
    }

    @Test
    void calculatesTotalAmountCorrectly() {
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
        when(purchaseRepository.save(any(Purchase.class))).thenAnswer(i -> persisted(i.getArgument(0)));

        PurchaseCreateRequest request = createRequest(
                businessId,
                supplierId,
                List.of(
                        itemRequest(p1Id, "50", "340.00"),
                        itemRequest(p2Id, "10", "250.50")));

        PurchaseResponse response = service.createPurchase(request);

        assertThat(response.getTotalAmount()).isEqualByComparingTo("19505.00");
        assertThat(response.getItems()).extracting("lineTotal")
                .containsExactly(new BigDecimal("17000.00"), new BigDecimal("2505.00"));
    }

    @Test
    void rejectsEmptyItems() {
        PurchaseCreateRequest request = createRequest(UUID.randomUUID(), UUID.randomUUID(), List.of());

        assertThatThrownBy(() -> service.createPurchase(request))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void updatesPendingPurchaseSuccessfully() {
        UUID businessId = UUID.randomUUID();
        UUID purchaseId = UUID.randomUUID();
        Purchase purchase = purchase(purchaseId, businessId, PurchaseStatus.PENDING);
        LocalDate newDeliveryDate = LocalDate.now().plusDays(5);

        when(businessRepository.findById(businessId)).thenReturn(Optional.of(purchase.getBusiness()));
        when(purchaseRepository.findByIdAndBusinessId(purchaseId, businessId)).thenReturn(Optional.of(purchase));
        when(purchaseRepository.save(purchase)).thenReturn(purchase);

        PurchaseUpdateRequest updateRequest = new PurchaseUpdateRequest();
        updateRequest.setExpectedDeliveryDate(newDeliveryDate);
        updateRequest.setNotes("Deliver before noon");

        PurchaseResponse response = service.updatePurchase(purchaseId, businessId, updateRequest);

        assertThat(response.getExpectedDeliveryDate()).isEqualTo(newDeliveryDate);
        assertThat(response.getNotes()).isEqualTo("Deliver before noon");
    }

    @Test
    void preventsEditingDeliveredPurchase() {
        UUID businessId = UUID.randomUUID();
        UUID purchaseId = UUID.randomUUID();
        Purchase purchase = purchase(purchaseId, businessId, PurchaseStatus.DELIVERED);

        when(businessRepository.findById(businessId)).thenReturn(Optional.of(purchase.getBusiness()));
        when(purchaseRepository.findByIdAndBusinessId(purchaseId, businessId)).thenReturn(Optional.of(purchase));

        PurchaseUpdateRequest updateRequest = new PurchaseUpdateRequest();
        updateRequest.setNotes("Attempted edit");

        assertThatThrownBy(() -> service.updatePurchase(purchaseId, businessId, updateRequest))
                .isInstanceOf(InvalidStatusTransitionException.class);
    }

    @Test
    void marksPurchaseAsDeliveredSuccessfully() {
        UUID businessId = UUID.randomUUID();
        UUID purchaseId = UUID.randomUUID();
        Purchase purchase = purchase(purchaseId, businessId, PurchaseStatus.CONFIRMED);
        LocalDate deliveredOn = LocalDate.of(2026, 11, 30);

        when(businessRepository.findById(businessId)).thenReturn(Optional.of(purchase.getBusiness()));
        when(purchaseRepository.findByIdAndBusinessId(purchaseId, businessId)).thenReturn(Optional.of(purchase));
        when(purchaseRepository.save(purchase)).thenReturn(purchase);

        PurchaseResponse response = service.markAsDelivered(purchaseId, businessId, deliveredOn);

        assertThat(response.getStatus()).isEqualTo(PurchaseStatus.DELIVERED);
        assertThat(response.getActualDeliveryDate()).isEqualTo(deliveredOn);
    }

    @Test
    void doesNotExposePurchaseFromAnotherBusiness() {
        UUID purchaseId = UUID.randomUUID();
        UUID requestedBusinessId = UUID.randomUUID();

        when(businessRepository.findById(requestedBusinessId)).thenReturn(Optional.of(business(requestedBusinessId, true)));
        when(purchaseRepository.findByIdAndBusinessId(purchaseId, requestedBusinessId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getPurchaseById(purchaseId, requestedBusinessId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void rejectsUnauthorizedBusinessAccess() {
        UUID businessId = UUID.randomUUID();
        when(businessRepository.findById(businessId))
                .thenReturn(Optional.of(business(businessId, true, UUID.randomUUID())));

        assertThatThrownBy(() -> service.getPurchasesByBusiness(businessId))
                .isInstanceOf(AccessDeniedException.class);
    }

    private PurchaseCreateRequest createRequest(UUID businessId, UUID supplierId, List<PurchaseItemRequest> items) {
        PurchaseCreateRequest request = new PurchaseCreateRequest();
        request.setBusinessId(businessId);
        request.setSupplierId(supplierId);
        request.setPurchaseDate(LocalDate.now());
        request.setItems(items);
        return request;
    }

    private PurchaseItemRequest itemRequest(UUID productId, String quantity, String unitPrice) {
        PurchaseItemRequest item = new PurchaseItemRequest();
        item.setProductId(productId);
        item.setQuantity(new BigDecimal(quantity));
        item.setUnit(ProductUnit.BAG);
        item.setUnitPrice(new BigDecimal(unitPrice));
        return item;
    }

    private Business business(UUID id, boolean active) {
        return business(id, active, authenticatedUserId);
    }

    private Business business(UUID id, boolean active, UUID ownerId) {
        User owner = new User();
        owner.setId(ownerId);
        Business business = new Business();
        business.setId(id);
        business.setBusinessName("Asha Hardware");
        business.setActive(active);
        business.setOwner(owner);
        return business;
    }

    private Supplier supplier(UUID id, Business business) {
        Supplier supplier = new Supplier();
        supplier.setId(id);
        supplier.setBusiness(business);
        supplier.setSupplierName("Sharma Traders");
        supplier.setPhoneNumber("9876543210");
        supplier.setActive(true);
        return supplier;
    }

    private Product product(UUID id, String name, Business business) {
        Product product = new Product();
        product.setId(id);
        product.setBusiness(business);
        product.setProductName(name);
        product.setUnit(ProductUnit.BAG);
        product.setActive(true);
        return product;
    }

    private Purchase purchase(UUID id, UUID businessId, PurchaseStatus status) {
        Business business = business(businessId, true);
        Supplier supplier = supplier(UUID.randomUUID(), business);
        Purchase purchase = new Purchase();
        purchase.setId(id);
        purchase.setBusiness(business);
        purchase.setSupplier(supplier);
        purchase.setPurchaseDate(LocalDate.now());
        purchase.setStatus(status);
        purchase.setTotalAmount(new BigDecimal("17000.00"));
        purchase.setItems(new ArrayList<>());
        purchase.setCreatedAt(LocalDateTime.now());
        purchase.setUpdatedAt(LocalDateTime.now());
        return purchase;
    }

    private Purchase persisted(Purchase purchase) {
        if (purchase.getId() == null) {
            purchase.setId(UUID.randomUUID());
        }
        if (purchase.getCreatedAt() == null) {
            purchase.setCreatedAt(LocalDateTime.now());
            purchase.setUpdatedAt(LocalDateTime.now());
        }
        return purchase;
    }
}
