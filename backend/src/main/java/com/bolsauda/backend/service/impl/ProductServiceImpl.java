package com.bolsauda.backend.service.impl;

import com.bolsauda.backend.dto.request.ProductCreateRequest;
import com.bolsauda.backend.dto.request.ProductUpdateRequest;
import com.bolsauda.backend.dto.response.ProductResponse;
import com.bolsauda.backend.entity.Business;
import com.bolsauda.backend.entity.Product;
import com.bolsauda.backend.exception.DuplicateResourceException;
import com.bolsauda.backend.exception.InactiveBusinessException;
import com.bolsauda.backend.exception.ResourceNotFoundException;
import com.bolsauda.backend.repository.ProductRepository;
import com.bolsauda.backend.security.BusinessAccessService;
import com.bolsauda.backend.service.ProductService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;
    private final BusinessAccessService businessAccessService;

    public ProductServiceImpl(ProductRepository productRepository, BusinessAccessService businessAccessService) {
        this.productRepository = productRepository;
        this.businessAccessService = businessAccessService;
    }

    @Override
    @Transactional
    public ProductResponse createProduct(ProductCreateRequest request) {
        Business business = businessAccessService.getAuthorizedBusiness(request.getBusinessId());
        if (!Boolean.TRUE.equals(business.getActive())) {
            throw new InactiveBusinessException("An inactive business cannot have new products");
        }
        String sku = normalizeSku(request.getSku());
        if (sku != null && productRepository.existsByBusinessIdAndSku(business.getId(), sku)) {
            throw new DuplicateResourceException(
                    "A product with SKU '" + sku + "' already exists for this business");
        }
        Product product = new Product();
        product.setBusiness(business);
        product.setActive(true);
        applyCreate(product, request, sku);
        return toResponse(productRepository.save(product));
    }

    @Override
    public ProductResponse getProductById(UUID productId, UUID businessId) {
        businessAccessService.getAuthorizedBusiness(businessId);
        return toResponse(findProduct(productId, businessId));
    }

    @Override
    public List<ProductResponse> getProductsByBusiness(UUID businessId) {
        businessAccessService.getAuthorizedBusiness(businessId);
        return productRepository.findByBusinessId(businessId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public ProductResponse updateProduct(UUID productId, UUID businessId, ProductUpdateRequest request) {
        businessAccessService.getAuthorizedBusiness(businessId);
        Product product = findProduct(productId, businessId);
        String sku = normalizeSku(request.getSku());
        if (sku != null && !sku.equals(product.getSku())
                && productRepository.existsByBusinessIdAndSku(businessId, sku)) {
            throw new DuplicateResourceException(
                    "A product with SKU '" + sku + "' already exists for this business");
        }
        applyUpdate(product, request, sku);
        return toResponse(productRepository.save(product));
    }

    @Override
    @Transactional
    public ProductResponse deactivateProduct(UUID productId, UUID businessId) {
        businessAccessService.getAuthorizedBusiness(businessId);
        Product product = findProduct(productId, businessId);
        product.setActive(false);
        return toResponse(productRepository.save(product));
    }

    @Override
    public List<ProductResponse> searchProducts(UUID businessId, String keyword) {
        businessAccessService.getAuthorizedBusiness(businessId);
        String term = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        return productRepository.searchByBusinessIdAndKeyword(businessId, term).stream()
                .map(this::toResponse)
                .toList();
    }

    // ── private helpers ──────────────────────────────────────────────────────

    private Product findProduct(UUID productId, UUID businessId) {
        return productRepository.findByIdAndBusinessId(productId, businessId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
    }

    /**
     * Normalize SKU: trim, upper-case. Returns null when input is blank so that
     * blank SKUs are stored as NULL rather than an empty string.
     */
    private String normalizeSku(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return raw.trim().toUpperCase(Locale.ROOT);
    }

    private String optional(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private void applyCreate(Product p, ProductCreateRequest r, String sku) {
        p.setProductName(r.getProductName().trim());
        p.setCategory(optional(r.getCategory()));
        p.setSku(sku);
        p.setUnit(r.getUnit());
        p.setDescription(optional(r.getDescription()));
    }

    private void applyUpdate(Product p, ProductUpdateRequest r, String sku) {
        p.setProductName(r.getProductName().trim());
        p.setCategory(optional(r.getCategory()));
        p.setSku(sku);
        p.setUnit(r.getUnit());
        p.setDescription(optional(r.getDescription()));
    }

    private ProductResponse toResponse(Product p) {
        Business b = p.getBusiness();
        return new ProductResponse(
                p.getId(), p.getProductName(), b.getId(), b.getBusinessName(),
                p.getCategory(), p.getSku(), p.getUnit(), p.getDescription(),
                p.getActive(), p.getCreatedAt(), p.getUpdatedAt());
    }
}
