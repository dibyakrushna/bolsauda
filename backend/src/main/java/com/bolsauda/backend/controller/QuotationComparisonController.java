package com.bolsauda.backend.controller;

import com.bolsauda.backend.dto.response.ApiResponse;
import com.bolsauda.backend.dto.response.QuotationComparisonResponse;
import com.bolsauda.backend.service.QuotationComparisonService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/comparisons")
public class QuotationComparisonController {

    private final QuotationComparisonService quotationComparisonService;

    public QuotationComparisonController(QuotationComparisonService quotationComparisonService) {
        this.quotationComparisonService = quotationComparisonService;
    }

    @GetMapping("/products/{productId}")
    public ResponseEntity<ApiResponse<QuotationComparisonResponse>> compareProduct(
            @PathVariable UUID productId,
            @RequestParam UUID businessId) {
        return ResponseEntity.ok(ApiResponse.success(
                "Quotation comparison retrieved successfully",
                quotationComparisonService.compareProduct(businessId, productId)));
    }
}
