package com.bolsauda.backend.dto.response;

/**
 * Resolution status for buyer business, supplier, and product records during approval review.
 */
public enum AiRecordStatus {
    EXISTING,
    NEW,
    POSSIBLE_DUPLICATE,
    MISSING_INFO
}
