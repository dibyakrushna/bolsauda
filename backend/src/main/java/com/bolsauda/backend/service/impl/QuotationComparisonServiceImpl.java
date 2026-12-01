package com.bolsauda.backend.service.impl;

import com.bolsauda.backend.dto.response.QuotationComparisonResponse;
import com.bolsauda.backend.dto.response.SupplierQuotationComparison;
import com.bolsauda.backend.entity.Business;
import com.bolsauda.backend.entity.Product;
import com.bolsauda.backend.entity.Quotation;
import com.bolsauda.backend.entity.QuotationItem;
import com.bolsauda.backend.entity.enums.QuotationStatus;
import com.bolsauda.backend.exception.ResourceNotFoundException;
import com.bolsauda.backend.repository.ProductRepository;
import com.bolsauda.backend.repository.QuotationRepository;
import com.bolsauda.backend.security.BusinessAccessService;
import com.bolsauda.backend.service.QuotationComparisonService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class QuotationComparisonServiceImpl implements QuotationComparisonService {

    private static final int MONETARY_SCALE = 2;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_UP;

    private final BusinessAccessService businessAccessService;
    private final ProductRepository productRepository;
    private final QuotationRepository quotationRepository;

    public QuotationComparisonServiceImpl(BusinessAccessService businessAccessService,
                                          ProductRepository productRepository,
                                          QuotationRepository quotationRepository) {
        this.businessAccessService = businessAccessService;
        this.productRepository = productRepository;
        this.quotationRepository = quotationRepository;
    }

    @Override
    public QuotationComparisonResponse compareProduct(UUID businessId, UUID productId) {
        businessAccessService.getAuthorizedBusiness(businessId);
        Product product = productRepository.findByIdAndBusinessId(productId, businessId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found in this business: " + productId));

        List<SupplierQuotationComparison> comparisons = quotationRepository
                .findConfirmedByBusinessIdAndProductIdForComparison(businessId, productId)
                .stream()
                .filter(quotation -> quotation.getStatus() == QuotationStatus.CONFIRMED)
                .flatMap(quotation -> quotation.getItems().stream()
                        .filter(item -> productId.equals(item.getProduct().getId()))
                        .filter(item -> item.getUnit() == product.getUnit())
                        .map(item -> toComparison(quotation, item)))
                .sorted(Comparator
                        .comparing(SupplierQuotationComparison::isTotalAmountComplete).reversed()
                        .thenComparing(SupplierQuotationComparison::getTotalAmount,
                                Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        QuotationComparisonResponse response = new QuotationComparisonResponse();
        response.setProductId(product.getId());
        response.setProductName(product.getProductName());
        response.setUnit(product.getUnit());
        response.setRequestedQuantity(null);
        response.setComparisons(comparisons);
        return response;
    }

    private SupplierQuotationComparison toComparison(Quotation quotation, QuotationItem item) {
        BigDecimal subtotal = item.getQuantity().multiply(item.getUnitPrice()).setScale(MONETARY_SCALE, ROUNDING);
        BigDecimal transportCharge = quotation.getTransportCharge();
        BigDecimal otherCharges = quotation.getOtherCharges();
        BigDecimal discount = quotation.getDiscountAmount() == null ? BigDecimal.ZERO : quotation.getDiscountAmount();

        SupplierQuotationComparison comparison = new SupplierQuotationComparison();
        comparison.setQuotationId(quotation.getId());
        comparison.setSupplierId(quotation.getSupplier().getId());
        comparison.setSupplierName(quotation.getSupplier().getSupplierName());
        comparison.setQuotedQuantity(item.getQuantity());
        comparison.setUnit(item.getUnit());
        comparison.setUnitPrice(item.getUnitPrice());
        comparison.setSubtotal(subtotal);
        comparison.setTransportCharge(transportCharge);
        comparison.setOtherCharges(otherCharges);
        comparison.setQuotationDate(quotation.getQuotationDate());
        comparison.setExpectedDeliveryDate(quotation.getExpectedDeliveryDate());

        if (transportCharge == null || otherCharges == null) {
            comparison.setTotalAmount(null);
            comparison.setTotalAmountComplete(false);
        } else {
            comparison.setTotalAmount(subtotal.add(transportCharge).add(otherCharges).subtract(discount)
                    .setScale(MONETARY_SCALE, ROUNDING));
            comparison.setTotalAmountComplete(true);
        }
        return comparison;
    }
}
