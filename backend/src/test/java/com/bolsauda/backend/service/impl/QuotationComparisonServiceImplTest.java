package com.bolsauda.backend.service.impl;

import com.bolsauda.backend.dto.response.QuotationComparisonResponse;
import com.bolsauda.backend.dto.response.SupplierQuotationComparison;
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
        assertThat(response.getComparisons().getFirst().getEffectiveLandedUnitCost()).isEqualByComparingTo("92.00");
        assertThat(response.getComparisons().get(1).getTotalAmount()).isEqualByComparingTo("1050.00");
        assertThat(response.isFairComparisonAvailable()).isTrue();
        assertThat(response.getLowestLandedCostQuotationId()).isEqualTo(cheapest.getId());
    }

    @Test
    void ranksDifferentQuantitiesByEffectiveLandedCostRatherThanRawTotal() {
        UUID businessId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Business business = business(businessId);
        Product product = product(productId, business, ProductUnit.BAG);

        // Prompt scenario + higher quantity with lower per-unit landed cost:
        // Maa Lakshmi: 300 bags @ 355 = 106,500 + 1,700 = 108,200 (360.67 / bag)
        // Shri Ganesh: 150 bags @ 390 = 58,500 + 2,200 = 60,700 (404.67 / bag)
        // Raw total of Shri Ganesh (60,700) is smaller, but Maa Lakshmi is cheaper per bag!
        Quotation maaLakshmi = quotation(business, product, "Maa Lakshmi Building", ProductUnit.BAG,
                "300", "355", "1700", "0", QuotationStatus.CONFIRMED);
        Quotation shriGanesh = quotation(business, product, "Shri Ganesh Traders", ProductUnit.BAG,
                "150", "390", "2200", "0", QuotationStatus.CONFIRMED);
        arrange(businessId, productId, business, product, List.of(shriGanesh, maaLakshmi));

        QuotationComparisonResponse response = service.compareProduct(businessId, productId);

        assertThat(response.isHasDifferentQuantities()).isTrue();
        assertThat(response.isFairComparisonAvailable()).isTrue();
        assertThat(response.getComparisons().getFirst().getSupplierName()).isEqualTo("Maa Lakshmi Building");
        assertThat(response.getComparisons().getFirst().getEffectiveLandedUnitCost()).isEqualByComparingTo("360.67");
        assertThat(response.getComparisons().get(1).getSupplierName()).isEqualTo("Shri Ganesh Traders");
        assertThat(response.getComparisons().get(1).getEffectiveLandedUnitCost()).isEqualByComparingTo("404.67");
        assertThat(response.getLowestLandedCostQuotationId()).isEqualTo(maaLakshmi.getId());
        assertThat(response.getLowestUnitPriceQuotationId()).isEqualTo(maaLakshmi.getId());
        assertThat(response.getWarnings()).anyMatch(w -> w.contains("different quantities"));
    }

    @Test
    void distinguishesLowestUnitPriceFromLowestLandedCostWhenChargesFlipWinner() {
        UUID businessId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Business business = business(businessId);
        Product product = product(productId, business, ProductUnit.BAG);

        // Supplier LowRate: 100 @ 350 + 3500 transport = 38500 -> Unit Price 350.00, Landed 385.00
        // Supplier LowLanded: 100 @ 360 + 500 transport = 36500 -> Unit Price 360.00, Landed 365.00
        Quotation lowUnitRate = quotation(business, product, "LowRate Hardware", ProductUnit.BAG,
                "100", "350", "3500", "0", QuotationStatus.CONFIRMED);
        Quotation lowLanded = quotation(business, product, "LowLanded Agency", ProductUnit.BAG,
                "100", "360", "500", "0", QuotationStatus.CONFIRMED);
        arrange(businessId, productId, business, product, List.of(lowUnitRate, lowLanded));

        QuotationComparisonResponse response = service.compareProduct(businessId, productId);

        assertThat(response.getLowestUnitPriceQuotationId()).isEqualTo(lowUnitRate.getId());
        assertThat(response.getLowestLandedCostQuotationId()).isEqualTo(lowLanded.getId());
        assertThat(response.getComparisons().getFirst().getSupplierName()).isEqualTo("LowLanded Agency");
        assertThat(response.getComparisons().getFirst().getEffectiveLandedUnitCost()).isEqualByComparingTo("365.00");
        assertThat(response.getComparisons().get(1).getEffectiveLandedUnitCost()).isEqualByComparingTo("385.00");
    }

    @Test
    void includesLoadingUnloadingOtherChargesDiscountAndGstWithoutDoubleCounting() {
        UUID businessId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Business business = business(businessId);
        Product product = product(productId, business, ProductUnit.BAG);

        // 100 bags @ 380 = 38000; transport=2500; persisted otherCharges=1000 (Loading: 500 + Unloading: 300 + Other: 200)
        // discount = 1000 -> pre-tax = 38000 + 2500 + 1000 - 1000 = 40500
        // GST 18% on 40500 = 7290.00 -> finalTotal = 47790.00 -> landed = 477.90 / BAG
        Quotation gstQuote = quotation(business, product, "Ramesh Traders", ProductUnit.BAG,
                "100", "380", "2500", "1000", QuotationStatus.CONFIRMED);
        gstQuote.setDiscountAmount(new BigDecimal("1000"));
        gstQuote.setNotes("Loading: 500 | Unloading: 300 | GST: 18%");

        // Second supplier also specifies GST (0% or 18%) so comparison is fair
        Quotation secondGstQuote = quotation(business, product, "Suresh Cement", ProductUnit.BAG,
                "150", "375", "1500", "0", QuotationStatus.CONFIRMED);
        secondGstQuote.setNotes("GST: 18%");

        arrange(businessId, productId, business, product, List.of(gstQuote, secondGstQuote));

        QuotationComparisonResponse response = service.compareProduct(businessId, productId);

        assertThat(response.isFairComparisonAvailable()).isTrue();
        SupplierQuotationComparison rameshRow = response.getComparisons().stream()
                .filter(c -> c.getSupplierName().equals("Ramesh Traders"))
                .findFirst()
                .orElseThrow();

        assertThat(rameshRow.getLoadingCharge()).isEqualByComparingTo("500.00");
        assertThat(rameshRow.getUnloadingCharge()).isEqualByComparingTo("300.00");
        assertThat(rameshRow.getOtherCharges()).isEqualByComparingTo("200.00");
        assertThat(rameshRow.getDiscountAmount()).isEqualByComparingTo("1000.00");
        assertThat(rameshRow.getGstPercent()).isEqualByComparingTo("18.00");
        assertThat(rameshRow.getGstAmount()).isEqualByComparingTo("7290.00");
        assertThat(rameshRow.getTotalAmount()).isEqualByComparingTo("47790.00");
        assertThat(rameshRow.getEffectiveLandedUnitCost()).isEqualByComparingTo("477.90");
    }

    @Test
    void allocatesMultiItemQuotationChargesProportionallyBySubtotalShare() {
        UUID businessId = UUID.randomUUID();
        UUID cementId = UUID.randomUUID();
        UUID steelId = UUID.randomUUID();
        Business business = business(businessId);
        Product cement = product(cementId, business, ProductUnit.BAG);
        Product steel = product(steelId, business, ProductUnit.TON);
        steel.setProductName("TMT Steel");

        Supplier supplier = new Supplier();
        supplier.setId(UUID.randomUUID());
        supplier.setSupplierName("Composite Supplier");
        supplier.setBusiness(business);

        Quotation multiQuote = new Quotation();
        multiQuote.setId(UUID.randomUUID());
        multiQuote.setBusiness(business);
        multiQuote.setSupplier(supplier);
        multiQuote.setStatus(QuotationStatus.CONFIRMED);
        multiQuote.setQuotationDate(LocalDate.now());
        multiQuote.setTransportCharge(new BigDecimal("2000"));
        multiQuote.setOtherCharges(BigDecimal.ZERO);

        // Cement: 100 bags @ 400 = 40,000 (40% share)
        // Steel: 1 TON @ 60,000 = 60,000 (60% share)
        // Total quote subtotal = 100,000; Cement gets 40% of 2000 transport = 800 -> 40,800 / 100 = 408.00/BAG
        QuotationItem cementItem = new QuotationItem();
        cementItem.setId(UUID.randomUUID());
        cementItem.setQuotation(multiQuote);
        cementItem.setProduct(cement);
        cementItem.setUnit(ProductUnit.BAG);
        cementItem.setQuantity(new BigDecimal("100"));
        cementItem.setUnitPrice(new BigDecimal("400"));

        QuotationItem steelItem = new QuotationItem();
        steelItem.setId(UUID.randomUUID());
        steelItem.setQuotation(multiQuote);
        steelItem.setProduct(steel);
        steelItem.setUnit(ProductUnit.TON);
        steelItem.setQuantity(new BigDecimal("1"));
        steelItem.setUnitPrice(new BigDecimal("60000"));

        multiQuote.setItems(List.of(cementItem, steelItem));
        arrange(businessId, cementId, business, cement, List.of(multiQuote));

        QuotationComparisonResponse response = service.compareProduct(businessId, cementId);
        SupplierQuotationComparison row = response.getComparisons().getFirst();

        assertThat(row.isMultiItemQuotation()).isTrue();
        assertThat(row.getQuotationItemCount()).isEqualTo(2);
        assertThat(row.getTransportCharge()).isEqualByComparingTo("800.00");
        assertThat(row.getAllocatedTotalAmount()).isEqualByComparingTo("40800.00");
        assertThat(row.getTotalAmount()).isEqualByComparingTo("102000.00");
        assertThat(row.getEffectiveLandedUnitCost()).isEqualByComparingTo("408.00");
        assertThat(response.getWarnings()).anyMatch(w -> w.contains("Multi-item quotation"));
    }

    @Test
    void preservesUnknownChargesAndBlocksCheapestWinnerDeclarationWhenIncomplete() {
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
        assertThat(response.getComparisons().get(1).getEffectiveLandedUnitCost()).isNull();
        assertThat(response.getComparisons().get(1).isTotalAmountComplete()).isFalse();
        assertThat(response.getComparisons().get(1).getTransportCharge()).isNull();
        assertThat(response.isHasIncompleteQuotations()).isTrue();
        assertThat(response.isFairComparisonAvailable()).isFalse();
        assertThat(response.getLowestLandedCostQuotationId()).isNull();
        assertThat(response.getWarnings()).anyMatch(w -> w.contains("incomplete charges"));
    }

    @Test
    void warnsAndBlocksWinnerDeclarationWhenGstTreatmentOrSpecificationsMismatch() {
        UUID businessId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Business business = business(businessId);
        Product product = product(productId, business, ProductUnit.BAG);

        Quotation withGstAndOpc53 = quotation(business, product, "Supplier A", ProductUnit.BAG,
                "100", "380", "500", "0", QuotationStatus.CONFIRMED);
        withGstAndOpc53.setNotes("GST: 18%");
        withGstAndOpc53.getItems().getFirst().setNotes("Quality/Spec: OPC 53 Grade");

        Quotation noGstAndOpc43 = quotation(business, product, "Supplier B", ProductUnit.BAG,
                "100", "370", "500", "0", QuotationStatus.CONFIRMED);
        noGstAndOpc43.getItems().getFirst().setNotes("Quality/Spec: OPC 43 Grade");

        arrange(businessId, productId, business, product, List.of(withGstAndOpc53, noGstAndOpc43));

        QuotationComparisonResponse response = service.compareProduct(businessId, productId);

        assertThat(response.isHasMixedGstTreatment()).isTrue();
        assertThat(response.isHasSpecificationMismatch()).isTrue();
        assertThat(response.isFairComparisonAvailable()).isFalse();
        assertThat(response.getLowestLandedCostQuotationId()).isNull();
        assertThat(response.getLowestUnitPriceQuotationId()).isNull();
        assertThat(response.getWarnings()).anyMatch(w -> w.contains("GST details"));
        assertThat(response.getWarnings()).anyMatch(w -> w.contains("specifications"));
    }

    @Test
    void excludesDifferentUnitsFromComparisonAndRecordsWarning() {
        UUID businessId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Business business = business(businessId);
        Product product = product(productId, business, ProductUnit.BAG);
        Quotation kilogramQuote = quotation(business, product, "Kg Supplier", ProductUnit.KG, "10", "100", "0", "0", QuotationStatus.CONFIRMED);
        arrange(businessId, productId, business, product, List.of(kilogramQuote));

        QuotationComparisonResponse response = service.compareProduct(businessId, productId);

        assertThat(response.getComparisons()).isEmpty();
        assertThat(response.getExcludedIncompatibleUnitCount()).isEqualTo(1);
        assertThat(response.getWarnings()).anyMatch(w -> w.contains("KG") && w.contains("BAG"));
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
        assertThat(response.isFairComparisonAvailable()).isFalse();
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
