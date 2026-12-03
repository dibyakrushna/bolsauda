package com.bolsauda.backend.service.impl;

import com.bolsauda.backend.dto.response.QuotationComparisonResponse;
import com.bolsauda.backend.dto.response.SupplierQuotationComparison;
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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@Transactional(readOnly = true)
public class QuotationComparisonServiceImpl implements QuotationComparisonService {

    private static final int MONETARY_SCALE = 2;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_UP;
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final String ALLOCATION_METHODOLOGY =
            "Single-item quotations allocate 100% of applicable charges, discounts, and GST to the item. "
                    + "Multi-item quotations allocate header charges, discounts, and explicit tax proportionally "
                    + "by item subtotal share (itemSubtotal / quotationSubtotal) using BigDecimal HALF_UP rounding. "
                    + "Effective landed cost per unit = allocated final total / quoted quantity.";

    private static final Pattern LOADING_PATTERN =
            Pattern.compile("(?:^|[|\\n,;])\\s*Loading:\\s*([0-9]+(?:\\.[0-9]+)?)", Pattern.CASE_INSENSITIVE);
    private static final Pattern UNLOADING_PATTERN =
            Pattern.compile("(?:^|[|\\n,;])\\s*Unloading:\\s*([0-9]+(?:\\.[0-9]+)?)", Pattern.CASE_INSENSITIVE);
    private static final Pattern GST_PERCENT_PATTERN =
            Pattern.compile("(?:^|[|\\n,;])\\s*GST:\\s*([0-9]+(?:\\.[0-9]+)?)\\s*%?", Pattern.CASE_INSENSITIVE);
    private static final Pattern TAX_AMOUNT_PATTERN =
            Pattern.compile("(?:^|[|\\n,;])\\s*Tax\\s*Amount:\\s*([0-9]+(?:\\.[0-9]+)?)", Pattern.CASE_INSENSITIVE);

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

        List<Quotation> confirmedQuotations = quotationRepository
                .findConfirmedByBusinessIdAndProductIdForComparison(businessId, productId)
                .stream()
                .filter(quotation -> quotation.getStatus() == QuotationStatus.CONFIRMED)
                .toList();

        int excludedIncompatibleUnitCount = 0;
        Set<String> incompatibleUnits = new LinkedHashSet<>();
        List<SupplierQuotationComparison> comparableRows = new ArrayList<>();
        List<String> rowLevelWarnings = new ArrayList<>();

        for (Quotation quotation : confirmedQuotations) {
            List<QuotationItem> matchingItems = quotation.getItems().stream()
                    .filter(item -> item.getProduct() != null && productId.equals(item.getProduct().getId()))
                    .toList();

            for (QuotationItem item : matchingItems) {
                if (item.getUnit() != product.getUnit()) {
                    excludedIncompatibleUnitCount++;
                    if (item.getUnit() != null) {
                        incompatibleUnits.add(item.getUnit().name());
                    }
                    continue;
                }
                comparableRows.add(toComparison(quotation, item, rowLevelWarnings));
            }
        }

        List<SupplierQuotationComparison> sortedComparisons = comparableRows.stream()
                .sorted(Comparator
                        .comparing(SupplierQuotationComparison::isTotalAmountComplete).reversed()
                        .thenComparing(SupplierQuotationComparison::getEffectiveLandedUnitCost,
                                Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(SupplierQuotationComparison::getUnitPrice,
                                Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(SupplierQuotationComparison::getAllocatedTotalAmount,
                                Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        boolean hasDifferentQuantities = sortedComparisons.stream()
                .map(row -> row.getQuotedQuantity().stripTrailingZeros())
                .distinct()
                .count() > 1;

        long incompleteCount = sortedComparisons.stream()
                .filter(row -> !row.isTotalAmountComplete())
                .count();
        boolean hasIncompleteQuotations = incompleteCount > 0;

        long withGstCount = sortedComparisons.stream()
                .filter(row -> row.getGstPercent() != null || row.getGstAmount() != null)
                .count();
        boolean hasMixedGstTreatment = withGstCount > 0 && withGstCount < sortedComparisons.size();

        Set<String> distinctNormalizedSpecs = new LinkedHashSet<>();
        boolean someMissingSpecs = false;
        for (SupplierQuotationComparison row : sortedComparisons) {
            String normalizedSpec = normalizeSpec(row.getSpecification());
            if (normalizedSpec == null) {
                someMissingSpecs = true;
            } else {
                distinctNormalizedSpecs.add(normalizedSpec);
            }
        }
        boolean hasSpecificationMismatch = distinctNormalizedSpecs.size() > 1;
        boolean hasPartialSpecCoverage = !distinctNormalizedSpecs.isEmpty() && someMissingSpecs;

        long completeCount = sortedComparisons.size() - incompleteCount;
        boolean fairComparisonAvailable = completeCount >= 1
                && !hasIncompleteQuotations
                && !hasMixedGstTreatment
                && !hasSpecificationMismatch;

        UUID lowestUnitPriceQuotationId = (!sortedComparisons.isEmpty() && !hasSpecificationMismatch)
                ? sortedComparisons.stream()
                        .min(Comparator
                                .comparing(SupplierQuotationComparison::getUnitPrice,
                                        Comparator.nullsLast(Comparator.naturalOrder()))
                                .thenComparing(SupplierQuotationComparison::getEffectiveLandedUnitCost,
                                        Comparator.nullsLast(Comparator.naturalOrder())))
                        .map(SupplierQuotationComparison::getQuotationId)
                        .orElse(null)
                : null;

        UUID lowestLandedCostQuotationId = fairComparisonAvailable
                ? sortedComparisons.getFirst().getQuotationId()
                : null;

        List<String> warnings = new ArrayList<>();
        if (excludedIncompatibleUnitCount > 0) {
            warnings.add(excludedIncompatibleUnitCount + " confirmed quotation item(s) used unit(s) "
                    + String.join(", ", incompatibleUnits) + " instead of " + product.getUnit()
                    + " and were excluded from direct comparison.");
        }
        if (hasDifferentQuantities) {
            warnings.add("Suppliers quoted different quantities. Rankings are based on effective landed cost per "
                    + product.getUnit() + " rather than raw quotation totals.");
        }
        if (hasIncompleteQuotations) {
            warnings.add(incompleteCount + " quotation(s) have incomplete charges (unknown transport or other charges). "
                    + "Cannot fairly declare a lowest landed cost until all charges are provided.");
        }
        if (hasMixedGstTreatment) {
            warnings.add("GST details are recorded on some quotations but unspecified on others. "
                    + "Verify whether rates include or exclude GST before selecting a cheapest supplier.");
        }
        if (hasSpecificationMismatch) {
            warnings.add("Product specifications or brands differ across quotations. "
                    + "Verify equivalence before declaring a cheapest supplier.");
        } else if (hasPartialSpecCoverage) {
            warnings.add("Some quotations list specific brand/grade notes while others do not; "
                    + "confirm specifications match before ordering.");
        }
        for (String rowWarning : rowLevelWarnings) {
            if (!warnings.contains(rowWarning)) {
                warnings.add(rowWarning);
            }
        }

        QuotationComparisonResponse response = new QuotationComparisonResponse();
        response.setProductId(product.getId());
        response.setProductName(product.getProductName());
        response.setProductCategory(product.getCategory());
        response.setProductSpecification(product.getDescription());
        response.setUnit(product.getUnit());
        response.setRequestedQuantity(null);
        response.setLowestUnitPriceQuotationId(lowestUnitPriceQuotationId);
        response.setLowestLandedCostQuotationId(lowestLandedCostQuotationId);
        response.setFairComparisonAvailable(fairComparisonAvailable);
        response.setHasDifferentQuantities(hasDifferentQuantities);
        response.setHasIncompleteQuotations(hasIncompleteQuotations);
        response.setHasMixedGstTreatment(hasMixedGstTreatment);
        response.setHasSpecificationMismatch(hasSpecificationMismatch);
        response.setExcludedIncompatibleUnitCount(excludedIncompatibleUnitCount);
        response.setAllocationMethodology(ALLOCATION_METHODOLOGY);
        response.setWarnings(warnings);
        response.setComparisons(sortedComparisons);
        return response;
    }

    private SupplierQuotationComparison toComparison(
            Quotation quotation,
            QuotationItem item,
            List<String> rowLevelWarnings) {
        BigDecimal itemSubtotal = item.getQuantity()
                .multiply(item.getUnitPrice())
                .setScale(MONETARY_SCALE, ROUNDING);

        List<QuotationItem> allItems = quotation.getItems();
        int itemCount = Math.max(1, allItems.size());
        boolean multiItem = itemCount > 1;
        BigDecimal quotationSubtotal = allItems.stream()
                .map(qi -> qi.getQuantity().multiply(qi.getUnitPrice()).setScale(MONETARY_SCALE, ROUNDING))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(MONETARY_SCALE, ROUNDING);

        if (multiItem) {
            rowLevelWarnings.add("Multi-item quotation (" + itemCount + " items): header charges, discounts, "
                    + "and taxes are allocated proportionally by item subtotal share.");
        }

        BigDecimal headerTransport = quotation.getTransportCharge();
        BigDecimal headerCombinedOther = quotation.getOtherCharges();
        BigDecimal headerDiscount = quotation.getDiscountAmount();
        BigDecimal discountOrZero = headerDiscount == null ? BigDecimal.ZERO : headerDiscount;

        String quotationNotes = quotation.getNotes();
        BigDecimal parsedLoading = parseDecimalFromNotes(quotationNotes, LOADING_PATTERN);
        BigDecimal parsedUnloading = parseDecimalFromNotes(quotationNotes, UNLOADING_PATTERN);
        BigDecimal parsedGstPercent = parseDecimalFromNotes(quotationNotes, GST_PERCENT_PATTERN);
        BigDecimal parsedTaxAmount = parseDecimalFromNotes(quotationNotes, TAX_AMOUNT_PATTERN);

        BigDecimal headerLoading = null;
        BigDecimal headerUnloading = null;
        BigDecimal headerResidualOther = headerCombinedOther;

        if (headerCombinedOther != null && (parsedLoading != null || parsedUnloading != null)) {
            BigDecimal sumLoadingUnloading = zeroIfNull(parsedLoading).add(zeroIfNull(parsedUnloading));
            if (headerCombinedOther.compareTo(sumLoadingUnloading) >= 0) {
                headerLoading = parsedLoading != null ? parsedLoading.setScale(MONETARY_SCALE, ROUNDING) : null;
                headerUnloading = parsedUnloading != null ? parsedUnloading.setScale(MONETARY_SCALE, ROUNDING) : null;
                headerResidualOther = headerCombinedOther.subtract(sumLoadingUnloading).setScale(MONETARY_SCALE, ROUNDING);
            } else {
                rowLevelWarnings.add("Quotation notes loading/unloading values exceed persisted other charges; "
                        + "persisted total charges are used without adjustment.");
            }
        }

        boolean baseChargesComplete = headerTransport != null && headerCombinedOther != null;

        BigDecimal quotationPreTaxTotal = null;
        BigDecimal quotationGstAmount = null;
        BigDecimal quotationFinalTotal = null;

        if (baseChargesComplete) {
            quotationPreTaxTotal = quotationSubtotal
                    .add(headerTransport)
                    .add(headerCombinedOther)
                    .subtract(discountOrZero)
                    .setScale(MONETARY_SCALE, ROUNDING);

            if (parsedTaxAmount != null) {
                quotationGstAmount = parsedTaxAmount.setScale(MONETARY_SCALE, ROUNDING);
            } else if (parsedGstPercent != null) {
                BigDecimal taxableBase = quotationPreTaxTotal.max(BigDecimal.ZERO);
                quotationGstAmount = taxableBase
                        .multiply(parsedGstPercent)
                        .divide(ONE_HUNDRED, MONETARY_SCALE, ROUNDING);
            }

            quotationFinalTotal = quotationPreTaxTotal
                    .add(zeroIfNull(quotationGstAmount))
                    .setScale(MONETARY_SCALE, ROUNDING);
        } else if (parsedTaxAmount != null) {
            quotationGstAmount = parsedTaxAmount.setScale(MONETARY_SCALE, ROUNDING);
        }

        BigDecimal allocatedTransport = allocate(headerTransport, itemSubtotal, quotationSubtotal, itemCount, multiItem);
        BigDecimal allocatedLoading = allocate(headerLoading, itemSubtotal, quotationSubtotal, itemCount, multiItem);
        BigDecimal allocatedUnloading = allocate(headerUnloading, itemSubtotal, quotationSubtotal, itemCount, multiItem);
        BigDecimal allocatedResidualOther = allocate(headerResidualOther, itemSubtotal, quotationSubtotal, itemCount, multiItem);
        BigDecimal allocatedCombinedOther = allocate(headerCombinedOther, itemSubtotal, quotationSubtotal, itemCount, multiItem);
        BigDecimal allocatedDiscount = allocate(headerDiscount, itemSubtotal, quotationSubtotal, itemCount, multiItem);

        BigDecimal allocatedTotalAmount = null;
        BigDecimal allocatedGstAmount = null;
        BigDecimal effectiveLandedUnitCost = null;

        if (baseChargesComplete) {
            if (!multiItem) {
                allocatedTotalAmount = quotationFinalTotal;
                allocatedGstAmount = quotationGstAmount;
            } else {
                BigDecimal allocatedPreTax = itemSubtotal
                        .add(allocatedTransport)
                        .add(allocatedCombinedOther)
                        .subtract(zeroIfNull(allocatedDiscount))
                        .setScale(MONETARY_SCALE, ROUNDING);

                if (parsedTaxAmount != null) {
                    allocatedGstAmount = allocate(parsedTaxAmount, itemSubtotal, quotationSubtotal, itemCount, true);
                } else if (parsedGstPercent != null) {
                    allocatedGstAmount = allocatedPreTax.max(BigDecimal.ZERO)
                            .multiply(parsedGstPercent)
                            .divide(ONE_HUNDRED, MONETARY_SCALE, ROUNDING);
                }

                allocatedTotalAmount = allocatedPreTax
                        .add(zeroIfNull(allocatedGstAmount))
                        .setScale(MONETARY_SCALE, ROUNDING);
            }

            if (item.getQuantity().signum() > 0 && allocatedTotalAmount != null) {
                effectiveLandedUnitCost = allocatedTotalAmount
                        .divide(item.getQuantity(), MONETARY_SCALE, ROUNDING);
            }
        } else if (quotationGstAmount != null) {
            allocatedGstAmount = allocate(quotationGstAmount, itemSubtotal, quotationSubtotal, itemCount, multiItem);
        }

        SupplierQuotationComparison comparison = new SupplierQuotationComparison();
        comparison.setQuotationId(quotation.getId());
        comparison.setSupplierId(quotation.getSupplier().getId());
        comparison.setSupplierName(quotation.getSupplier().getSupplierName());
        comparison.setQuotationNumber(quotation.getQuotationNumber());
        comparison.setSpecification(trimToNull(item.getNotes()));
        comparison.setQuotedQuantity(item.getQuantity());
        comparison.setUnit(item.getUnit());
        comparison.setUnitPrice(item.getUnitPrice());
        comparison.setSubtotal(itemSubtotal);
        comparison.setTransportCharge(allocatedTransport);
        comparison.setLoadingCharge(allocatedLoading);
        comparison.setUnloadingCharge(allocatedUnloading);
        comparison.setOtherCharges(allocatedResidualOther);
        comparison.setDiscountAmount(allocatedDiscount);
        comparison.setGstPercent(parsedGstPercent != null ? parsedGstPercent.setScale(MONETARY_SCALE, ROUNDING) : null);
        comparison.setGstAmount(allocatedGstAmount);
        comparison.setAllocatedTotalAmount(allocatedTotalAmount);
        comparison.setEffectiveLandedUnitCost(effectiveLandedUnitCost);
        comparison.setQuotationSubtotal(quotationSubtotal);
        comparison.setTotalAmount(quotationFinalTotal);
        comparison.setTotalAmountComplete(baseChargesComplete);
        comparison.setMultiItemQuotation(multiItem);
        comparison.setQuotationItemCount(itemCount);
        comparison.setNotes(trimToNull(quotationNotes));
        comparison.setQuotationDate(quotation.getQuotationDate());
        comparison.setExpectedDeliveryDate(quotation.getExpectedDeliveryDate());
        return comparison;
    }

    private BigDecimal allocate(
            BigDecimal headerAmount,
            BigDecimal itemSubtotal,
            BigDecimal quotationSubtotal,
            int itemCount,
            boolean multiItem) {
        if (headerAmount == null) {
            return null;
        }
        if (!multiItem) {
            return headerAmount.setScale(MONETARY_SCALE, ROUNDING);
        }
        if (quotationSubtotal.signum() > 0) {
            return headerAmount
                    .multiply(itemSubtotal)
                    .divide(quotationSubtotal, MONETARY_SCALE, ROUNDING);
        }
        return headerAmount.divide(BigDecimal.valueOf(itemCount), MONETARY_SCALE, ROUNDING);
    }

    private BigDecimal parseDecimalFromNotes(String notes, Pattern pattern) {
        if (notes == null || notes.isBlank()) {
            return null;
        }
        Matcher matcher = pattern.matcher(notes);
        if (!matcher.find()) {
            return null;
        }
        try {
            return new BigDecimal(matcher.group(1));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private BigDecimal zeroIfNull(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String normalizeSpec(String rawSpec) {
        String trimmed = trimToNull(rawSpec);
        if (trimmed == null) {
            return null;
        }
        return String.join(" ", trimmed.toLowerCase(Locale.ROOT).split("\\s+"));
    }
}
