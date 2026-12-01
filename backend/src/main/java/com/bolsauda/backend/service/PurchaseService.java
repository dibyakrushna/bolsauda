package com.bolsauda.backend.service;

import com.bolsauda.backend.dto.request.PurchaseCreateRequest;
import com.bolsauda.backend.dto.request.PurchaseUpdateRequest;
import com.bolsauda.backend.dto.response.PurchaseResponse;
import com.bolsauda.backend.entity.enums.PurchaseStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface PurchaseService {

    PurchaseResponse createPurchase(PurchaseCreateRequest request);

    PurchaseResponse getPurchaseById(UUID purchaseId, UUID businessId);

    List<PurchaseResponse> getPurchasesByBusiness(UUID businessId);

    PurchaseResponse updatePurchase(UUID purchaseId, UUID businessId, PurchaseUpdateRequest request);

    PurchaseResponse updatePurchaseStatus(UUID purchaseId, UUID businessId, PurchaseStatus status);

    PurchaseResponse markAsDelivered(UUID purchaseId, UUID businessId, LocalDate actualDeliveryDate);
}
