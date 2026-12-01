package com.bolsauda.backend.service;

import com.bolsauda.backend.dto.request.SupplierCreateRequest;
import com.bolsauda.backend.dto.request.SupplierUpdateRequest;
import com.bolsauda.backend.dto.response.SupplierResponse;
import java.util.List;
import java.util.UUID;

public interface SupplierService {
    SupplierResponse createSupplier(SupplierCreateRequest request);
    SupplierResponse getSupplierById(UUID supplierId, UUID businessId);
    List<SupplierResponse> getSuppliersByBusiness(UUID businessId);
    SupplierResponse updateSupplier(UUID supplierId, UUID businessId, SupplierUpdateRequest request);
    SupplierResponse deactivateSupplier(UUID supplierId, UUID businessId);
    List<SupplierResponse> searchSuppliers(UUID businessId, String keyword);
}
