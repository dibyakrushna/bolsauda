package com.bolsauda.backend.service;

import com.bolsauda.backend.dto.response.QuotationComparisonResponse;

import java.util.UUID;

public interface QuotationComparisonService {

    QuotationComparisonResponse compareProduct(UUID businessId, UUID productId);
}
