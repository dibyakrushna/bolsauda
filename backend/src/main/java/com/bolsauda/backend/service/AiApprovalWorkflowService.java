package com.bolsauda.backend.service;

import com.bolsauda.backend.dto.request.AiApproveCreateRequest;
import com.bolsauda.backend.dto.request.AiRecordCheckRequest;
import com.bolsauda.backend.dto.response.AiApproveCreateResponse;
import com.bolsauda.backend.dto.response.AiRecordCheckResponse;

/**
 * Coordinates pre-approval duplicate/existence checking and atomic creation of approved
 * buyer business, supplier, product, and quotation records.
 */
public interface AiApprovalWorkflowService {

    AiRecordCheckResponse checkRecords(AiRecordCheckRequest request);

    AiApproveCreateResponse approveAndCreateRecords(AiApproveCreateRequest request);
}
