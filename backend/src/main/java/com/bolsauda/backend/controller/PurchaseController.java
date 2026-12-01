package com.bolsauda.backend.controller;

import com.bolsauda.backend.dto.request.PurchaseCreateRequest;
import com.bolsauda.backend.dto.request.PurchaseUpdateRequest;
import com.bolsauda.backend.dto.response.ApiResponse;
import com.bolsauda.backend.dto.response.PurchaseResponse;
import com.bolsauda.backend.entity.enums.PurchaseStatus;
import com.bolsauda.backend.service.PurchaseService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * REST controller for Purchase Management.
 *
 * NOTE: businessId is passed as a query parameter as a temporary access-scoping
 * mechanism. It will be replaced by JWT-based ownership resolution once
 * authentication is implemented.
 */
@RestController
@RequestMapping("/api/purchases")
public class PurchaseController {

    private final PurchaseService purchaseService;

    public PurchaseController(PurchaseService purchaseService) {
        this.purchaseService = purchaseService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<PurchaseResponse>> create(
            @Valid @RequestBody PurchaseCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Purchase created successfully",
                        purchaseService.createPurchase(request)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<PurchaseResponse>> get(
            @PathVariable UUID id,
            @RequestParam UUID businessId) {
        return ResponseEntity.ok(ApiResponse.success("Purchase retrieved successfully",
                purchaseService.getPurchaseById(id, businessId)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<PurchaseResponse>>> getAll(
            @RequestParam UUID businessId) {
        return ResponseEntity.ok(ApiResponse.success("Purchases retrieved successfully",
                purchaseService.getPurchasesByBusiness(businessId)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<PurchaseResponse>> update(
            @PathVariable UUID id,
            @RequestParam UUID businessId,
            @Valid @RequestBody PurchaseUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Purchase updated successfully",
                purchaseService.updatePurchase(id, businessId, request)));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<PurchaseResponse>> updateStatus(
            @PathVariable UUID id,
            @RequestParam UUID businessId,
            @RequestParam PurchaseStatus status) {
        return ResponseEntity.ok(ApiResponse.success("Purchase status updated successfully",
                purchaseService.updatePurchaseStatus(id, businessId, status)));
    }

    @PatchMapping("/{id}/deliver")
    public ResponseEntity<ApiResponse<PurchaseResponse>> markAsDelivered(
            @PathVariable UUID id,
            @RequestParam UUID businessId,
            @RequestParam(required = false) LocalDate actualDeliveryDate) {
        return ResponseEntity.ok(ApiResponse.success("Purchase marked as delivered",
                purchaseService.markAsDelivered(id, businessId, actualDeliveryDate)));
    }
}
