package com.bolsauda.backend.service.impl;

import com.bolsauda.backend.dto.request.PurchaseCreateRequest;
import com.bolsauda.backend.dto.request.PurchaseItemRequest;
import com.bolsauda.backend.dto.request.PurchaseUpdateRequest;
import com.bolsauda.backend.dto.response.PurchaseItemResponse;
import com.bolsauda.backend.dto.response.PurchaseResponse;
import com.bolsauda.backend.entity.Business;
import com.bolsauda.backend.entity.Product;
import com.bolsauda.backend.entity.Purchase;
import com.bolsauda.backend.entity.PurchaseItem;
import com.bolsauda.backend.entity.Quotation;
import com.bolsauda.backend.entity.Supplier;
import com.bolsauda.backend.entity.enums.PurchaseStatus;
import com.bolsauda.backend.exception.InactiveBusinessException;
import com.bolsauda.backend.exception.InvalidStatusTransitionException;
import com.bolsauda.backend.exception.ResourceNotFoundException;
import com.bolsauda.backend.repository.ProductRepository;
import com.bolsauda.backend.repository.PurchaseRepository;
import com.bolsauda.backend.repository.QuotationRepository;
import com.bolsauda.backend.repository.SupplierRepository;
import com.bolsauda.backend.security.BusinessAccessService;
import com.bolsauda.backend.service.PurchaseService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class PurchaseServiceImpl implements PurchaseService {

    private static final int MONETARY_SCALE = 2;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_UP;

    private final PurchaseRepository purchaseRepository;
    private final BusinessAccessService businessAccessService;
    private final SupplierRepository supplierRepository;
    private final ProductRepository productRepository;
    private final QuotationRepository quotationRepository;

    public PurchaseServiceImpl(PurchaseRepository purchaseRepository,
                               BusinessAccessService businessAccessService,
                               SupplierRepository supplierRepository,
                               ProductRepository productRepository,
                               QuotationRepository quotationRepository) {
        this.purchaseRepository = purchaseRepository;
        this.businessAccessService = businessAccessService;
        this.supplierRepository = supplierRepository;
        this.productRepository = productRepository;
        this.quotationRepository = quotationRepository;
    }

    @Override
    @Transactional
    public PurchaseResponse createPurchase(PurchaseCreateRequest request) {
        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new IllegalArgumentException("At least one purchase item is required");
        }

        Business business = requireActiveBusiness(request.getBusinessId());
        Supplier supplier = requireSupplierInBusiness(request.getSupplierId(), business.getId());
        Quotation quotation = resolveOptionalQuotation(request.getQuotationId(), business.getId(), supplier.getId());

        Purchase purchase = new Purchase();
        purchase.setBusiness(business);
        purchase.setSupplier(supplier);
        purchase.setQuotation(quotation);
        purchase.setPurchaseNumber(optional(request.getPurchaseNumber()));
        purchase.setPurchaseDate(request.getPurchaseDate());
        purchase.setExpectedDeliveryDate(request.getExpectedDeliveryDate());
        purchase.setNotes(optional(request.getNotes()));
        purchase.setStatus(PurchaseStatus.PENDING);

        List<PurchaseItem> items = buildItems(purchase, request.getItems(), business.getId());
        purchase.setItems(items);
        purchase.setTotalAmount(calculateTotalAmount(items));

        return toResponse(purchaseRepository.save(purchase));
    }

    @Override
    public PurchaseResponse getPurchaseById(UUID purchaseId, UUID businessId) {
        return toResponse(findPurchase(purchaseId, businessId));
    }

    @Override
    public List<PurchaseResponse> getPurchasesByBusiness(UUID businessId) {
        businessAccessService.getAuthorizedBusiness(businessId);
        return purchaseRepository.findByBusinessId(businessId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public PurchaseResponse updatePurchase(UUID purchaseId, UUID businessId, PurchaseUpdateRequest request) {
        Purchase purchase = findPurchase(purchaseId, businessId);
        if (purchase.getStatus() != PurchaseStatus.PENDING) {
            throw new InvalidStatusTransitionException(
                    "Only PENDING purchases can be edited. Current status: " + purchase.getStatus());
        }
        purchase.setExpectedDeliveryDate(request.getExpectedDeliveryDate());
        purchase.setNotes(optional(request.getNotes()));
        return toResponse(purchaseRepository.save(purchase));
    }

    @Override
    @Transactional
    public PurchaseResponse updatePurchaseStatus(UUID purchaseId, UUID businessId, PurchaseStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Purchase status is required");
        }
        Purchase purchase = findPurchase(purchaseId, businessId);
        ensureMutableStatus(purchase);

        purchase.setStatus(status);
        if (status == PurchaseStatus.DELIVERED && purchase.getActualDeliveryDate() == null) {
            purchase.setActualDeliveryDate(LocalDate.now());
        }
        return toResponse(purchaseRepository.save(purchase));
    }

    @Override
    @Transactional
    public PurchaseResponse markAsDelivered(UUID purchaseId, UUID businessId, LocalDate actualDeliveryDate) {
        Purchase purchase = findPurchase(purchaseId, businessId);
        ensureMutableStatus(purchase);

        purchase.setStatus(PurchaseStatus.DELIVERED);
        purchase.setActualDeliveryDate(actualDeliveryDate != null ? actualDeliveryDate : LocalDate.now());
        return toResponse(purchaseRepository.save(purchase));
    }

    private void ensureMutableStatus(Purchase purchase) {
        if (purchase.getStatus() == PurchaseStatus.DELIVERED || purchase.getStatus() == PurchaseStatus.CANCELLED) {
            throw new InvalidStatusTransitionException(
                    "Cannot change status of a " + purchase.getStatus() + " purchase");
        }
    }

    private Purchase findPurchase(UUID purchaseId, UUID businessId) {
        businessAccessService.getAuthorizedBusiness(businessId);
        return purchaseRepository.findByIdAndBusinessId(purchaseId, businessId)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase not found: " + purchaseId));
    }

    private Business requireActiveBusiness(UUID businessId) {
        Business business = businessAccessService.getAuthorizedBusiness(businessId);
        if (!Boolean.TRUE.equals(business.getActive())) {
            throw new InactiveBusinessException("An inactive business cannot create purchases");
        }
        return business;
    }

    private Supplier requireSupplierInBusiness(UUID supplierId, UUID businessId) {
        return supplierRepository.findByIdAndBusinessId(supplierId, businessId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found in this business: " + supplierId));
    }

    private Product requireProductInBusiness(UUID productId, UUID businessId) {
        return productRepository.findByIdAndBusinessId(productId, businessId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found in this business: " + productId));
    }

    private Quotation resolveOptionalQuotation(UUID quotationId, UUID businessId, UUID supplierId) {
        if (quotationId == null) {
            return null;
        }
        Quotation quotation = quotationRepository.findByIdAndBusinessIdWithItems(quotationId, businessId)
                .orElseThrow(() -> new ResourceNotFoundException("Quotation not found in this business: " + quotationId));
        if (!quotation.getSupplier().getId().equals(supplierId)) {
            throw new IllegalArgumentException("Quotation does not belong to the specified supplier");
        }
        return quotation;
    }

    private List<PurchaseItem> buildItems(Purchase purchase, List<PurchaseItemRequest> itemRequests, UUID businessId) {
        List<PurchaseItem> items = new ArrayList<>();
        for (PurchaseItemRequest itemRequest : itemRequests) {
            Product product = requireProductInBusiness(itemRequest.getProductId(), businessId);
            PurchaseItem item = new PurchaseItem();
            item.setPurchase(purchase);
            item.setProduct(product);
            item.setQuantity(itemRequest.getQuantity().setScale(4, ROUNDING));
            item.setUnit(itemRequest.getUnit());
            item.setUnitPrice(itemRequest.getUnitPrice().setScale(MONETARY_SCALE, ROUNDING));
            items.add(item);
        }
        return items;
    }

    private BigDecimal calculateTotalAmount(List<PurchaseItem> items) {
        return items.stream()
                .map(this::calculateLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(MONETARY_SCALE, ROUNDING);
    }

    private BigDecimal calculateLineTotal(PurchaseItem item) {
        return item.getQuantity()
                .multiply(item.getUnitPrice())
                .setScale(MONETARY_SCALE, ROUNDING);
    }

    private String optional(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private PurchaseResponse toResponse(Purchase purchase) {
        PurchaseResponse response = new PurchaseResponse();
        response.setId(purchase.getId());
        response.setBusinessId(purchase.getBusiness().getId());
        response.setSupplierId(purchase.getSupplier().getId());
        response.setSupplierName(purchase.getSupplier().getSupplierName());
        response.setQuotationId(purchase.getQuotation() != null ? purchase.getQuotation().getId() : null);
        response.setPurchaseNumber(purchase.getPurchaseNumber());
        response.setPurchaseDate(purchase.getPurchaseDate());
        response.setExpectedDeliveryDate(purchase.getExpectedDeliveryDate());
        response.setActualDeliveryDate(purchase.getActualDeliveryDate());
        response.setTotalAmount(purchase.getTotalAmount());
        response.setNotes(purchase.getNotes());
        response.setStatus(purchase.getStatus());

        List<PurchaseItemResponse> itemResponses = purchase.getItems().stream()
                .map(item -> new PurchaseItemResponse(
                        item.getId(),
                        item.getProduct().getId(),
                        item.getProduct().getProductName(),
                        item.getQuantity(),
                        item.getUnit(),
                        item.getUnitPrice(),
                        calculateLineTotal(item)))
                .toList();
        response.setItems(itemResponses);
        return response;
    }
}
