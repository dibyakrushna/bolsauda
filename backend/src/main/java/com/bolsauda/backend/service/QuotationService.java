package com.bolsauda.backend.service;

import com.bolsauda.backend.dto.request.QuotationCreateRequest;
import com.bolsauda.backend.dto.request.QuotationUpdateRequest;
import com.bolsauda.backend.dto.response.QuotationResponse;

import java.util.List;
import java.util.UUID;

public interface QuotationService {

    QuotationResponse createQuotation(QuotationCreateRequest request);

    QuotationResponse getQuotationById(UUID quotationId, UUID businessId);

    List<QuotationResponse> getQuotationsByBusiness(UUID businessId);

    QuotationResponse updateQuotation(UUID quotationId, UUID businessId, QuotationUpdateRequest request);

    QuotationResponse confirmQuotation(UUID quotationId, UUID businessId);

    QuotationResponse rejectQuotation(UUID quotationId, UUID businessId);

    QuotationResponse expireQuotation(UUID quotationId, UUID businessId);
}
