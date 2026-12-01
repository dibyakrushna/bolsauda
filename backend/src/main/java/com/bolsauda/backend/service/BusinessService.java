package com.bolsauda.backend.service;

import com.bolsauda.backend.dto.request.BusinessCreateRequest;
import com.bolsauda.backend.dto.request.BusinessUpdateRequest;
import com.bolsauda.backend.dto.response.BusinessResponse;

import java.util.List;
import java.util.UUID;

public interface BusinessService {
    BusinessResponse createBusiness(BusinessCreateRequest request);
    BusinessResponse getBusinessById(UUID businessId);
    List<BusinessResponse> getMyBusinesses();
    BusinessResponse updateBusiness(UUID businessId, BusinessUpdateRequest request);
    BusinessResponse deactivateBusiness(UUID businessId);
}
