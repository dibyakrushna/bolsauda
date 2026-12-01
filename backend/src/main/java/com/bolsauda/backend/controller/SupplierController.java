package com.bolsauda.backend.controller;

import com.bolsauda.backend.dto.request.SupplierCreateRequest;
import com.bolsauda.backend.dto.request.SupplierUpdateRequest;
import com.bolsauda.backend.dto.response.ApiResponse;
import com.bolsauda.backend.dto.response.SupplierResponse;
import com.bolsauda.backend.service.SupplierService;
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

@RestController
@Validated
@RequestMapping("/api/suppliers")
public class SupplierController {
    private final SupplierService supplierService;
    public SupplierController(SupplierService supplierService) { this.supplierService = supplierService; }

    /** businessId is temporary until authenticated-user context replaces it with JWT-based authorization. */
    @PostMapping public ResponseEntity<ApiResponse<SupplierResponse>> create(@Valid @RequestBody SupplierCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Supplier created successfully", supplierService.createSupplier(request)));
    }
    @GetMapping("/{id}") public ResponseEntity<ApiResponse<SupplierResponse>> get(@PathVariable UUID id, @RequestParam UUID businessId) {
        return ResponseEntity.ok(ApiResponse.success("Supplier retrieved successfully", supplierService.getSupplierById(id, businessId)));
    }
    @GetMapping public ResponseEntity<ApiResponse<List<SupplierResponse>>> getAll(@RequestParam UUID businessId) {
        return ResponseEntity.ok(ApiResponse.success("Suppliers retrieved successfully", supplierService.getSuppliersByBusiness(businessId)));
    }
    @PutMapping("/{id}") public ResponseEntity<ApiResponse<SupplierResponse>> update(@PathVariable UUID id, @RequestParam UUID businessId, @Valid @RequestBody SupplierUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Supplier updated successfully", supplierService.updateSupplier(id, businessId, request)));
    }
    @PatchMapping("/{id}/deactivate") public ResponseEntity<ApiResponse<SupplierResponse>> deactivate(@PathVariable UUID id, @RequestParam UUID businessId) {
        return ResponseEntity.ok(ApiResponse.success("Supplier deactivated successfully", supplierService.deactivateSupplier(id, businessId)));
    }
    @GetMapping("/search") public ResponseEntity<ApiResponse<List<SupplierResponse>>> search(@RequestParam UUID businessId, @RequestParam @NotBlank(message = "Keyword is required") String keyword) {
        return ResponseEntity.ok(ApiResponse.success("Suppliers retrieved successfully", supplierService.searchSuppliers(businessId, keyword)));
    }
}
