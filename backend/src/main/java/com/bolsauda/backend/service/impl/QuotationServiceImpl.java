package com.bolsauda.backend.service.impl;

import com.bolsauda.backend.dto.request.QuotationCreateRequest;
import com.bolsauda.backend.dto.request.QuotationItemRequest;
import com.bolsauda.backend.dto.request.QuotationUpdateRequest;
import com.bolsauda.backend.dto.response.QuotationItemResponse;
import com.bolsauda.backend.dto.response.QuotationResponse;
import com.bolsauda.backend.entity.Business;
import com.bolsauda.backend.entity.Product;
import com.bolsauda.backend.entity.Quotation;
import com.bolsauda.backend.entity.QuotationItem;
import com.bolsauda.backend.entity.Supplier;
import com.bolsauda.backend.entity.enums.QuotationStatus;
import com.bolsauda.backend.exception.InactiveBusinessException;
import com.bolsauda.backend.exception.InvalidStatusTransitionException;
import com.bolsauda.backend.exception.ResourceNotFoundException;
import com.bolsauda.backend.repository.ProductRepository;
import com.bolsauda.backend.repository.QuotationRepository;
import com.bolsauda.backend.repository.SupplierRepository;
import com.bolsauda.backend.security.BusinessAccessService;
import com.bolsauda.backend.service.QuotationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Financial calculation rules (see AGENTS.md):
 * - All arithmetic uses BigDecimal with HALF_UP rounding to 2 decimal places.
 * - lineTotal = quantity × unitPrice (rounded to 2 dp).
 * - subtotal   = Σ lineTotals.
 * - totalAmount = subtotal + transportCharge + otherCharges − discountAmount.
 * - If transportCharge OR otherCharges is null (unknown), totalAmount is null
 *   and totalAmountComplete = false.
 *   discountAmount null is treated as zero because "no discount" is unambiguous.
 */
@Service
@Transactional(readOnly = true)
public class QuotationServiceImpl implements QuotationService {

    private static final int MONETARY_SCALE = 2;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_UP;

    private final QuotationRepository quotationRepository;
    private final BusinessAccessService businessAccessService;
    private final SupplierRepository supplierRepository;
    private final ProductRepository productRepository;

    public QuotationServiceImpl(QuotationRepository quotationRepository,
                                BusinessAccessService businessAccessService,
                                SupplierRepository supplierRepository,
                                ProductRepository productRepository) {
        this.quotationRepository = quotationRepository;
        this.businessAccessService = businessAccessService;
        this.supplierRepository = supplierRepository;
        this.productRepository = productRepository;
    }

    // ── Create ──────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public QuotationResponse createQuotation(QuotationCreateRequest req) {
        validateRequest(req.getQuotationDate(), req.getExpectedDeliveryDate(), req.getItems());
        Business business = requireActiveBusiness(req.getBusinessId());
        Supplier supplier = requireSupplierInBusiness(req.getSupplierId(), business.getId());

        Quotation quotation = new Quotation();
        quotation.setBusiness(business);
        quotation.setSupplier(supplier);
        quotation.setStatus(QuotationStatus.DRAFT);
        applyHeaderFields(quotation, req.getQuotationNumber(), req.getQuotationDate(),
                req.getExpectedDeliveryDate(), req.getTransportCharge(),
                req.getOtherCharges(), req.getDiscountAmount(), req.getNotes());

        List<QuotationItem> items = buildItems(quotation, req.getItems(), business.getId());
        quotation.setItems(items);

        return toResponse(quotationRepository.save(quotation));
    }

    // ── Read ─────────────────────────────────────────────────────────────────

    @Override
    public QuotationResponse getQuotationById(UUID quotationId, UUID businessId) {
        businessAccessService.getAuthorizedBusiness(businessId);
        Quotation q = quotationRepository.findByIdAndBusinessIdWithItems(quotationId, businessId)
                .orElseThrow(() -> new ResourceNotFoundException("Quotation not found: " + quotationId));
        return toResponse(q);
    }

    @Override
    public List<QuotationResponse> getQuotationsByBusiness(UUID businessId) {
        businessAccessService.getAuthorizedBusiness(businessId);
        return quotationRepository.findByBusinessId(businessId).stream()
                .map(this::toResponse)
                .toList();
    }

    // ── Update ───────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public QuotationResponse updateQuotation(UUID quotationId, UUID businessId, QuotationUpdateRequest req) {
        Quotation quotation = requireDraftQuotation(quotationId, businessId);
        validateRequest(req.getQuotationDate(), req.getExpectedDeliveryDate(), req.getItems());
        applyHeaderFields(quotation, req.getQuotationNumber(), req.getQuotationDate(),
                req.getExpectedDeliveryDate(), req.getTransportCharge(),
                req.getOtherCharges(), req.getDiscountAmount(), req.getNotes());

        // Replace items (orphanRemoval handles deletion of old items)
        quotation.getItems().clear();
        List<QuotationItem> newItems = buildItems(quotation, req.getItems(), businessId);
        quotation.getItems().addAll(newItems);

        return toResponse(quotationRepository.save(quotation));
    }

    // ── Status transitions ───────────────────────────────────────────────────

    @Override
    @Transactional
    public QuotationResponse confirmQuotation(UUID quotationId, UUID businessId) {
        return transitionStatus(quotationId, businessId, QuotationStatus.CONFIRMED);
    }

    @Override
    @Transactional
    public QuotationResponse rejectQuotation(UUID quotationId, UUID businessId) {
        return transitionStatus(quotationId, businessId, QuotationStatus.REJECTED);
    }

    @Override
    @Transactional
    public QuotationResponse expireQuotation(UUID quotationId, UUID businessId) {
        return transitionStatus(quotationId, businessId, QuotationStatus.EXPIRED);
    }

    // ── Private helpers ──────────────────────────────────────────────────────

    private QuotationResponse transitionStatus(UUID quotationId, UUID businessId, QuotationStatus target) {
        Quotation q = requireDraftQuotation(quotationId, businessId);
        q.setStatus(target);
        return toResponse(quotationRepository.save(q));
    }

    private Quotation requireDraftQuotation(UUID quotationId, UUID businessId) {
        businessAccessService.getAuthorizedBusiness(businessId);
        Quotation q = quotationRepository.findByIdAndBusinessIdWithItems(quotationId, businessId)
                .orElseThrow(() -> new ResourceNotFoundException("Quotation not found: " + quotationId));
        if (q.getStatus() != QuotationStatus.DRAFT) {
            throw new InvalidStatusTransitionException(
                    "Only DRAFT quotations can be modified. Current status: " + q.getStatus());
        }
        return q;
    }

    private Business requireActiveBusiness(UUID businessId) {
        Business business = businessAccessService.getAuthorizedBusiness(businessId);
        if (!Boolean.TRUE.equals(business.getActive())) {
            throw new InactiveBusinessException("An inactive business cannot have new quotations");
        }
        return business;
    }

    private Supplier requireSupplierInBusiness(UUID supplierId, UUID businessId) {
        return supplierRepository.findByIdAndBusinessId(supplierId, businessId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Supplier not found in this business: " + supplierId));
    }

    private Product requireProductInBusiness(UUID productId, UUID businessId) {
        return productRepository.findByIdAndBusinessId(productId, businessId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Product not found in this business: " + productId));
    }

    private List<QuotationItem> buildItems(Quotation quotation, List<QuotationItemRequest> reqs, UUID businessId) {
        List<QuotationItem> items = new ArrayList<>();
        Set<UUID> productIds = new HashSet<>();
        for (QuotationItemRequest r : reqs) {
            if (r == null || r.getProductId() == null || r.getQuantity() == null || r.getUnit() == null || r.getUnitPrice() == null) {
                throw new IllegalArgumentException("Each quotation item must include product, quantity, unit, and unit price");
            }
            if (r.getQuantity().signum() <= 0) {
                throw new IllegalArgumentException("Quotation item quantity must be greater than zero");
            }
            if (r.getUnitPrice().signum() < 0) {
                throw new IllegalArgumentException("Quotation item unit price must not be negative");
            }
            if (!productIds.add(r.getProductId())) {
                throw new IllegalArgumentException("Duplicate product entries are not allowed in a quotation");
            }
            Product product = requireProductInBusiness(r.getProductId(), businessId);
            QuotationItem item = new QuotationItem();
            item.setQuotation(quotation);
            item.setProduct(product);
            item.setQuantity(r.getQuantity().setScale(4, ROUNDING));
            item.setUnit(r.getUnit());
            item.setUnitPrice(r.getUnitPrice().setScale(MONETARY_SCALE, ROUNDING));
            item.setNotes(r.getNotes());
            items.add(item);
        }
        return items;
    }

    private void validateRequest(java.time.LocalDate quotationDate, java.time.LocalDate expectedDeliveryDate,
                                 List<QuotationItemRequest> items) {
        if (quotationDate == null) {
            throw new IllegalArgumentException("Quotation date is required");
        }
        if (expectedDeliveryDate != null && expectedDeliveryDate.isBefore(quotationDate)) {
            throw new IllegalArgumentException("Expected delivery date cannot be before quotation date");
        }
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("At least one quotation item is required");
        }
    }

    private void applyHeaderFields(Quotation q, String number, java.time.LocalDate date,
                                   java.time.LocalDate delivery, BigDecimal transport,
                                   BigDecimal other, BigDecimal discount, String notes) {
        q.setQuotationNumber(number == null || number.isBlank() ? null : number.trim());
        q.setQuotationDate(date);
        q.setExpectedDeliveryDate(delivery);
        q.setTransportCharge(transport == null ? null : transport.setScale(MONETARY_SCALE, ROUNDING));
        q.setOtherCharges(other == null ? null : other.setScale(MONETARY_SCALE, ROUNDING));
        q.setDiscountAmount(discount == null ? null : discount.setScale(MONETARY_SCALE, ROUNDING));
        q.setNotes(notes == null || notes.isBlank() ? null : notes.trim());
    }

    // ── Mapping & financial calculation ──────────────────────────────────────

    private QuotationResponse toResponse(Quotation q) {
        QuotationResponse r = new QuotationResponse();
        r.setId(q.getId());
        r.setBusinessId(q.getBusiness().getId());
        r.setBusinessName(q.getBusiness().getBusinessName());
        r.setSupplierId(q.getSupplier().getId());
        r.setSupplierName(q.getSupplier().getSupplierName());
        r.setQuotationNumber(q.getQuotationNumber());
        r.setQuotationDate(q.getQuotationDate());
        r.setExpectedDeliveryDate(q.getExpectedDeliveryDate());
        r.setTransportCharge(q.getTransportCharge());
        r.setOtherCharges(q.getOtherCharges());
        r.setDiscountAmount(q.getDiscountAmount());
        r.setNotes(q.getNotes());
        r.setStatus(q.getStatus());
        r.setCreatedAt(q.getCreatedAt());
        r.setUpdatedAt(q.getUpdatedAt());

        List<QuotationItemResponse> itemResponses = q.getItems().stream()
                .map(this::toItemResponse)
                .toList();
        r.setItems(itemResponses);

        // subtotal is always computable
        BigDecimal subtotal = itemResponses.stream()
                .map(QuotationItemResponse::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(MONETARY_SCALE, ROUNDING);
        r.setSubtotal(subtotal);

        // Total is only computable when all additive charges are known.
        // NULL charge means unknown — must not be treated as zero.
        BigDecimal transport = q.getTransportCharge();
        BigDecimal other = q.getOtherCharges();
        BigDecimal discount = q.getDiscountAmount() != null ? q.getDiscountAmount() : BigDecimal.ZERO;

        if (transport == null || other == null) {
            r.setTotalAmount(null);
            r.setTotalAmountComplete(false);
        } else {
            BigDecimal total = subtotal.add(transport).add(other).subtract(discount)
                    .setScale(MONETARY_SCALE, ROUNDING);
            r.setTotalAmount(total);
            r.setTotalAmountComplete(true);
        }

        return r;
    }

    private QuotationItemResponse toItemResponse(QuotationItem item) {
        // lineTotal = quantity × unitPrice, rounded to 2 dp
        BigDecimal lineTotal = item.getQuantity()
                .multiply(item.getUnitPrice())
                .setScale(MONETARY_SCALE, ROUNDING);
        return new QuotationItemResponse(
                item.getId(),
                item.getProduct().getId(),
                item.getProduct().getProductName(),
                item.getQuantity(),
                item.getUnit(),
                item.getUnitPrice(),
                lineTotal,
                item.getNotes());
    }
}
