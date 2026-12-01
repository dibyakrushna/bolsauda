package com.bolsauda.backend.service.impl;

import com.bolsauda.backend.dto.request.ProductCreateRequest;
import com.bolsauda.backend.dto.request.ProductUpdateRequest;
import com.bolsauda.backend.entity.Business;
import com.bolsauda.backend.entity.Product;
import com.bolsauda.backend.entity.User;
import com.bolsauda.backend.entity.enums.ProductUnit;
import com.bolsauda.backend.exception.DuplicateResourceException;
import com.bolsauda.backend.exception.InactiveBusinessException;
import com.bolsauda.backend.exception.ResourceNotFoundException;
import com.bolsauda.backend.repository.BusinessRepository;
import com.bolsauda.backend.repository.ProductRepository;
import com.bolsauda.backend.security.BusinessAccessService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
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
class ProductServiceImplTest {

    @Mock private ProductRepository productRepository;
    @Mock private BusinessRepository businessRepository;
    private ProductServiceImpl service;
    private UUID authenticatedUserId;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        authenticatedUserId = UUID.randomUUID();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(authenticatedUserId, null, Collections.emptyList()));
        service = new ProductServiceImpl(productRepository, new BusinessAccessService(businessRepository));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createsProductForActiveBusiness() {
        UUID businessId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Business business = business(businessId, true);
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business));
        when(productRepository.existsByBusinessIdAndSku(businessId, "CEM-50")).thenReturn(false);
        when(productRepository.save(any(Product.class)))
                .thenAnswer(i -> persisted(i.getArgument(0), productId));

        var response = service.createProduct(createRequest(businessId, "CEM-50"));

        assertThat(response.getId()).isEqualTo(productId);
        assertThat(response.getBusinessId()).isEqualTo(businessId);
        ArgumentCaptor<Product> cap = ArgumentCaptor.forClass(Product.class);
        verify(productRepository).save(cap.capture());
        assertThat(cap.getValue().getSku()).isEqualTo("CEM-50");
    }

    @Test
    void skuIsUpperCasedBeforeStorage() {
        UUID businessId = UUID.randomUUID();
        Business business = business(businessId, true);
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business));
        when(productRepository.existsByBusinessIdAndSku(businessId, "CEM-50")).thenReturn(false);
        when(productRepository.save(any(Product.class)))
                .thenAnswer(i -> persisted(i.getArgument(0), UUID.randomUUID()));

        service.createProduct(createRequest(businessId, "cem-50"));

        ArgumentCaptor<Product> cap = ArgumentCaptor.forClass(Product.class);
        verify(productRepository).save(cap.capture());
        assertThat(cap.getValue().getSku()).isEqualTo("CEM-50");
    }

    @Test
    void rejectsMissingBusiness() {
        UUID businessId = UUID.randomUUID();
        when(businessRepository.findById(businessId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.createProduct(createRequest(businessId, null)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void rejectsInactiveBusiness() {
        UUID businessId = UUID.randomUUID();
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business(businessId, false)));
        assertThatThrownBy(() -> service.createProduct(createRequest(businessId, null)))
                .isInstanceOf(InactiveBusinessException.class);
    }

    @Test
    void rejectsUnauthorizedBusinessAccess() {
        UUID businessId = UUID.randomUUID();
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business(businessId, true, UUID.randomUUID())));
        assertThatThrownBy(() -> service.getProductsByBusiness(businessId))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void rejectsDuplicateSkuWithinBusiness() {
        UUID businessId = UUID.randomUUID();
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business(businessId, true)));
        when(productRepository.existsByBusinessIdAndSku(businessId, "CEM-50")).thenReturn(true);
        assertThatThrownBy(() -> service.createProduct(createRequest(businessId, "CEM-50")))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void allowsSameSkuInDifferentBusiness() {
        UUID secondBusiness = UUID.randomUUID();
        when(businessRepository.findById(secondBusiness)).thenReturn(Optional.of(business(secondBusiness, true)));
        when(productRepository.existsByBusinessIdAndSku(secondBusiness, "CEM-50")).thenReturn(false);
        when(productRepository.save(any(Product.class)))
                .thenAnswer(i -> persisted(i.getArgument(0), UUID.randomUUID()));

        service.createProduct(createRequest(secondBusiness, "CEM-50"));

        verify(productRepository).existsByBusinessIdAndSku(secondBusiness, "CEM-50");
    }

    @Test
    void retrievesProductWithinCorrectBusiness() {
        UUID businessId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Business business = business(businessId, true);
        Product product = product(productId, business);
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business));
        when(productRepository.findByIdAndBusinessId(productId, businessId))
                .thenReturn(Optional.of(product));

        assertThat(service.getProductById(productId, businessId).getBusinessId())
                .isEqualTo(businessId);
    }

    @Test
    void doesNotExposeProductFromAnotherBusiness() {
        UUID productId = UUID.randomUUID();
        UUID requestedBusinessId = UUID.randomUUID();
        when(businessRepository.findById(requestedBusinessId)).thenReturn(Optional.of(business(requestedBusinessId, true)));
        when(productRepository.findByIdAndBusinessId(productId, requestedBusinessId))
                .thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getProductById(productId, requestedBusinessId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updatesProductWithoutChangingBusiness() {
        UUID businessId = UUID.randomUUID();
        Business business = business(businessId, true);
        Product product = product(UUID.randomUUID(), business);
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business));
        when(productRepository.findByIdAndBusinessId(product.getId(), businessId))
                .thenReturn(Optional.of(product));
        when(productRepository.save(product)).thenReturn(product);

        ProductUpdateRequest request = updateRequest("New Cement", "NEWSKU", ProductUnit.BAG);
        service.updateProduct(product.getId(), businessId, request);

        assertThat(product.getProductName()).isEqualTo("New Cement");
        assertThat(product.getBusiness()).isSameAs(business);
    }

    @Test
    void deactivatesProductWithoutDeletingIt() {
        UUID businessId = UUID.randomUUID();
        Business business = business(businessId, true);
        Product product = product(UUID.randomUUID(), business);
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business));
        when(productRepository.findByIdAndBusinessId(product.getId(), businessId))
                .thenReturn(Optional.of(product));
        when(productRepository.save(product)).thenReturn(product);

        assertThat(service.deactivateProduct(product.getId(), businessId).getActive()).isFalse();
        verify(productRepository).save(product);
    }

    @Test
    void searchIsOnlyScopedToBusiness() {
        UUID businessId = UUID.randomUUID();
        Business business = business(businessId, true);
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business));
        when(productRepository.searchByBusinessIdAndKeyword(businessId, "cement"))
                .thenReturn(List.of(product(UUID.randomUUID(), business)));

        assertThat(service.searchProducts(businessId, "Cement")).hasSize(1);
        verify(productRepository).searchByBusinessIdAndKeyword(businessId, "cement");
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    private ProductCreateRequest createRequest(UUID businessId, String sku) {
        ProductCreateRequest r = new ProductCreateRequest();
        r.setProductName("OPC Cement");
        r.setBusinessId(businessId);
        r.setSku(sku);
        r.setUnit(ProductUnit.BAG);
        return r;
    }

    private ProductUpdateRequest updateRequest(String name, String sku, ProductUnit unit) {
        ProductUpdateRequest r = new ProductUpdateRequest();
        r.setProductName(name);
        r.setSku(sku);
        r.setUnit(unit);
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

    private Product product(UUID id, Business business) {
        Product p = new Product();
        p.setId(id);
        p.setBusiness(business);
        p.setProductName("OPC Cement");
        p.setSku("CEM-50");
        p.setUnit(ProductUnit.BAG);
        p.setActive(true);
        p.setCreatedAt(LocalDateTime.now());
        p.setUpdatedAt(LocalDateTime.now());
        return p;
    }

    private Product persisted(Product product, UUID id) {
        product.setId(id);
        product.setCreatedAt(LocalDateTime.now());
        product.setUpdatedAt(LocalDateTime.now());
        return product;
    }
}
