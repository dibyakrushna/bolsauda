package com.bolsauda.backend.controller;

import com.bolsauda.backend.dto.request.BusinessCreateRequest;
import com.bolsauda.backend.dto.request.BusinessUpdateRequest;
import com.bolsauda.backend.dto.response.ApiResponse;
import com.bolsauda.backend.dto.response.BusinessResponse;
import com.bolsauda.backend.service.BusinessService;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/businesses")
public class BusinessController {
    private final BusinessService businessService;

    public BusinessController(BusinessService businessService) { this.businessService = businessService; }

    @PostMapping
    public ResponseEntity<ApiResponse<BusinessResponse>> createBusiness(@Valid @RequestBody BusinessCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Business created successfully", businessService.createBusiness(request)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<BusinessResponse>> getBusiness(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success("Business retrieved successfully", businessService.getBusinessById(id)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<BusinessResponse>>> getMyBusinesses() {
        return ResponseEntity.ok(ApiResponse.success("Businesses retrieved successfully", businessService.getMyBusinesses()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<BusinessResponse>> updateBusiness(
            @PathVariable UUID id, @Valid @RequestBody BusinessUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Business updated successfully", businessService.updateBusiness(id, request)));
    }

    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<ApiResponse<BusinessResponse>> deactivateBusiness(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success("Business deactivated successfully", businessService.deactivateBusiness(id)));
    }
}
