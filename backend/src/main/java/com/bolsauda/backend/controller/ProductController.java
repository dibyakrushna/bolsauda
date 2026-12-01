package com.bolsauda.backend.controller;

import com.bolsauda.backend.dto.request.ProductCreateRequest;
import com.bolsauda.backend.dto.request.ProductUpdateRequest;
import com.bolsauda.backend.dto.response.ApiResponse;
import com.bolsauda.backend.dto.response.ProductResponse;
import com.bolsauda.backend.service.ProductService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * REST controller for Product Management.
 *
 * NOTE: businessId is passed as a query parameter as a temporary access-scoping
 * mechanism. It will be replaced by JWT-based ownership resolution once
 * authentication is implemented.
 */
@RestController
@Validated
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ProductResponse>> create(
            @Valid @RequestBody ProductCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Product created successfully",
                        productService.createProduct(request)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ProductResponse>> get(
            @PathVariable UUID id,
            @RequestParam UUID businessId) {
        return ResponseEntity.ok(ApiResponse.success("Product retrieved successfully",
                productService.getProductById(id, businessId)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<ProductResponse>>> getAll(
            @RequestParam UUID businessId) {
        return ResponseEntity.ok(ApiResponse.success("Products retrieved successfully",
                productService.getProductsByBusiness(businessId)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<ProductResponse>> update(
            @PathVariable UUID id,
            @RequestParam UUID businessId,
            @Valid @RequestBody ProductUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Product updated successfully",
                productService.updateProduct(id, businessId, request)));
    }

    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<ApiResponse<ProductResponse>> deactivate(
            @PathVariable UUID id,
            @RequestParam UUID businessId) {
        return ResponseEntity.ok(ApiResponse.success("Product deactivated successfully",
                productService.deactivateProduct(id, businessId)));
    }

    @GetMapping("/search")
    public ResponseEntity<ApiResponse<List<ProductResponse>>> search(
            @RequestParam UUID businessId,
            @RequestParam @NotBlank(message = "Keyword is required") String keyword) {
        return ResponseEntity.ok(ApiResponse.success("Products retrieved successfully",
                productService.searchProducts(businessId, keyword)));
    }
}
