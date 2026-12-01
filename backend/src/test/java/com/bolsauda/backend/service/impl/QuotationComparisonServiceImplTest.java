package com.bolsauda.backend.service.impl;

import com.bolsauda.backend.dto.response.QuotationComparisonResponse;
import com.bolsauda.backend.entity.Business;
import com.bolsauda.backend.entity.Product;
import com.bolsauda.backend.entity.Quotation;
import com.bolsauda.backend.entity.QuotationItem;
import com.bolsauda.backend.entity.Supplier;
import com.bolsauda.backend.entity.User;
import com.bolsauda.backend.entity.enums.ProductUnit;
import com.bolsauda.backend.entity.enums.QuotationStatus;
import com.bolsauda.backend.exception.ResourceNotFoundException;
import com.bolsauda.backend.repository.BusinessRepository;
import com.bolsauda.backend.repository.ProductRepository;
import com.bolsauda.backend.repository.QuotationRepository;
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
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class QuotationComparisonServiceImplTest {

    @Mock private BusinessRepository businessRepository;
    @Mock private ProductRepository productRepository;
    @Mock private QuotationRepository quotationRepository;
    private QuotationComparisonServiceImpl service;
    private UUID authenticatedUserId;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        authenticatedUserId = UUID.randomUUID();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(authenticatedUserId, null, Collections.emptyList()));
        service = new QuotationComparisonServiceImpl(
                new BusinessAccessService(businessRepository), productRepository, quotationRepository);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void comparesTwoSuppliersAndRanksLowestCompleteTotalFirst() {
        UUID businessId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Business business = business(businessId);
        Product product = product(productId, business, ProductUnit.BAG);
        Quotation expensive = quotation(business, product, "Supplier A", ProductUnit.BAG, "10", "100", "50", "0", QuotationStatus.CONFIRMED);
        Quotation cheapest = quotation(business, product, "Supplier B", ProductUnit.BAG, "10", "90", "20", "0", QuotationStatus.CONFIRMED);
        arrange(businessId, productId, business, product, List.of(expensive, cheapest));

        QuotationComparisonResponse response = service.compareProduct(businessId, productId);

        assertThat(response.getComparisons()).hasSize(2);
        assertThat(response.getComparisons().getFirst().getSupplierName()).isEqualTo("Supplier B");
        assertThat(response.getComparisons().getFirst().getTotalAmount()).isEqualByComparingTo("920.00");
        assertThat(response.getComparisons().get(1).getTotalAmount()).isEqualByComparingTo("1050.00");
    }

    @Test
    void preservesUnknownChargesAndDoesNotRankIncompleteQuotationAsCheapest() {
        UUID businessId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Business business = business(businessId);
        Product product = product(productId, business, ProductUnit.BAG);
        Quotation incomplete = quotation(business, product, "Unknown Charges", ProductUnit.BAG, "10", "1", null, "0", QuotationStatus.CONFIRMED);
        Quotation complete = quotation(business, product, "Known Charges", ProductUnit.BAG, "10", "100", "0", "0", QuotationStatus.CONFIRMED);
        arrange(businessId, productId, business, product, List.of(incomplete, complete));

        QuotationComparisonResponse response = service.compareProduct(businessId, productId);

        assertThat(response.getComparisons().getFirst().getSupplierName()).isEqualTo("Known Charges");
        assertThat(response.getComparisons().get(1).getTotalAmount()).isNull();
        assertThat(response.getComparisons().get(1).isTotalAmountComplete()).isFalse();
        assertThat(response.getComparisons().get(1).getTransportCharge()).isNull();
    }

    @Test
    void excludesDifferentUnitsFromComparison() {
        UUID businessId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Business business = business(businessId);
        Product product = product(productId, business, ProductUnit.BAG);
        Quotation kilogramQuote = quotation(business, product, "Kg Supplier", ProductUnit.KG, "10", "100", "0", "0", QuotationStatus.CONFIRMED);
        arrange(businessId, productId, business, product, List.of(kilogramQuote));

        assertThat(service.compareProduct(businessId, productId).getComparisons()).isEmpty();
    }

    @Test
    void rejectsProductAccessFromAnotherBusiness() {
        UUID businessId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business(businessId)));
        when(productRepository.findByIdAndBusinessId(productId, businessId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.compareProduct(businessId, productId))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(quotationRepository, never()).findConfirmedByBusinessIdAndProductIdForComparison(businessId, productId);
    }

    @Test
    void excludesRejectedQuotations() {
        assertThat(comparisonsForStatus(QuotationStatus.REJECTED)).isEmpty();
    }

    @Test
    void excludesExpiredQuotations() {
        assertThat(comparisonsForStatus(QuotationStatus.EXPIRED)).isEmpty();
    }

    @Test
    void returnsEmptyComparisonWhenNoConfirmedQuotationExists() {
        UUID businessId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Business business = business(businessId);
        Product product = product(productId, business, ProductUnit.BAG);
        arrange(businessId, productId, business, product, List.of());

        QuotationComparisonResponse response = service.compareProduct(businessId, productId);

        assertThat(response.getProductId()).isEqualTo(productId);
        assertThat(response.getComparisons()).isEmpty();
    }

    private List<?> comparisonsForStatus(QuotationStatus status) {
        UUID businessId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Business business = business(businessId);
        Product product = product(productId, business, ProductUnit.BAG);
        arrange(businessId, productId, business, product,
                List.of(quotation(business, product, "Supplier", ProductUnit.BAG, "1", "100", "0", "0", status)));
        return service.compareProduct(businessId, productId).getComparisons();
    }

    private void arrange(UUID businessId, UUID productId, Business business, Product product, List<Quotation> quotations) {
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business));
        when(productRepository.findByIdAndBusinessId(productId, businessId)).thenReturn(Optional.of(product));
        when(quotationRepository.findConfirmedByBusinessIdAndProductIdForComparison(businessId, productId)).thenReturn(quotations);
    }

    @Test
    void rejectsComparisonForUnauthorizedBusiness() {
        UUID businessId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Business otherUsersBusiness = business(businessId, UUID.randomUUID());
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(otherUsersBusiness));

        assertThatThrownBy(() -> service.compareProduct(businessId, productId))
                .isInstanceOf(AccessDeniedException.class);
        verify(quotationRepository, never()).findConfirmedByBusinessIdAndProductIdForComparison(businessId, productId);
    }

    private Business business(UUID id) { return business(id, authenticatedUserId); }
    private Business business(UUID id, UUID ownerId) {
        User owner = new User(); owner.setId(ownerId);
        Business business = new Business(); business.setId(id); business.setBusinessName("Asha Hardware"); business.setOwner(owner);
        return business;
    }
    private Product product(UUID id, Business business, ProductUnit unit) { Product product = new Product(); product.setId(id); product.setBusiness(business); product.setProductName("Cement"); product.setUnit(unit); return product; }
    private Quotation quotation(Business business, Product product, String supplierName, ProductUnit unit, String quantity,
                                String unitPrice, String transport, String other, QuotationStatus status) {
        Supplier supplier = new Supplier(); supplier.setId(UUID.randomUUID()); supplier.setSupplierName(supplierName); supplier.setBusiness(business);
        Quotation quotation = new Quotation(); quotation.setId(UUID.randomUUID()); quotation.setBusiness(business); quotation.setSupplier(supplier);
        quotation.setStatus(status); quotation.setQuotationDate(LocalDate.now());
        quotation.setTransportCharge(transport == null ? null : new BigDecimal(transport)); quotation.setOtherCharges(other == null ? null : new BigDecimal(other));
        QuotationItem item = new QuotationItem(); item.setId(UUID.randomUUID()); item.setQuotation(quotation); item.setProduct(product);
        item.setUnit(unit); item.setQuantity(new BigDecimal(quantity)); item.setUnitPrice(new BigDecimal(unitPrice));
        quotation.setItems(List.of(item));
        return quotation;
    }
}
