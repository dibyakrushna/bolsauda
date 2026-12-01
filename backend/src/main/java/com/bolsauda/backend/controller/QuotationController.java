package com.bolsauda.backend.controller;

import com.bolsauda.backend.dto.request.QuotationCreateRequest;
import com.bolsauda.backend.dto.request.QuotationUpdateRequest;
import com.bolsauda.backend.dto.response.ApiResponse;
import com.bolsauda.backend.dto.response.QuotationResponse;
import com.bolsauda.backend.service.QuotationService;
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

import java.util.List;
import java.util.UUID;

/**
 * REST controller for Quotation Management.
 *
 * NOTE: businessId is passed as a query parameter as a temporary access-scoping
 * mechanism. It will be replaced by JWT-based ownership resolution once
 * authentication is implemented.
 */
@RestController
@RequestMapping("/api/quotations")
public class QuotationController {

    private final QuotationService quotationService;

    public QuotationController(QuotationService quotationService) {
        this.quotationService = quotationService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<QuotationResponse>> create(
            @Valid @RequestBody QuotationCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Quotation created successfully",
                        quotationService.createQuotation(request)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<QuotationResponse>> get(
            @PathVariable UUID id,
            @RequestParam UUID businessId) {
        return ResponseEntity.ok(ApiResponse.success("Quotation retrieved successfully",
                quotationService.getQuotationById(id, businessId)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<QuotationResponse>>> getAll(
            @RequestParam UUID businessId) {
        return ResponseEntity.ok(ApiResponse.success("Quotations retrieved successfully",
                quotationService.getQuotationsByBusiness(businessId)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<QuotationResponse>> update(
            @PathVariable UUID id,
            @RequestParam UUID businessId,
            @Valid @RequestBody QuotationUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Quotation updated successfully",
                quotationService.updateQuotation(id, businessId, request)));
    }

    @PatchMapping("/{id}/confirm")
    public ResponseEntity<ApiResponse<QuotationResponse>> confirm(
            @PathVariable UUID id,
            @RequestParam UUID businessId) {
        return ResponseEntity.ok(ApiResponse.success("Quotation confirmed successfully",
                quotationService.confirmQuotation(id, businessId)));
    }

    @PatchMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<QuotationResponse>> reject(
            @PathVariable UUID id,
            @RequestParam UUID businessId) {
        return ResponseEntity.ok(ApiResponse.success("Quotation rejected successfully",
                quotationService.rejectQuotation(id, businessId)));
    }

    @PatchMapping("/{id}/expire")
    public ResponseEntity<ApiResponse<QuotationResponse>> expire(
            @PathVariable UUID id,
            @RequestParam UUID businessId) {
        return ResponseEntity.ok(ApiResponse.success("Quotation expired successfully",
                quotationService.expireQuotation(id, businessId)));
    }
}
