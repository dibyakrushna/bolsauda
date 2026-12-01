package com.bolsauda.backend.dto.response;

import java.util.List;
import java.util.UUID;

/**
 * Structured status report for buyer business, supplier, and product records prior to approval.
 */
public class AiRecordCheckResponse {

    private AiRecordEntityCheck businessCheck;
    private AiRecordEntityCheck supplierCheck;
    private List<AiRecordItemCheck> items;
    private boolean canApproveAndCreate;
    private List<String> warnings;

    public AiRecordCheckResponse() {
    }

    public AiRecordCheckResponse(
            AiRecordEntityCheck businessCheck,
            AiRecordEntityCheck supplierCheck,
            List<AiRecordItemCheck> items,
            boolean canApproveAndCreate,
            List<String> warnings) {
        this.businessCheck = businessCheck;
        this.supplierCheck = supplierCheck;
        this.items = items;
        this.canApproveAndCreate = canApproveAndCreate;
        this.warnings = warnings;
    }

    public AiRecordEntityCheck getBusinessCheck() {
        return businessCheck;
    }

    public void setBusinessCheck(AiRecordEntityCheck businessCheck) {
        this.businessCheck = businessCheck;
    }

    public AiRecordEntityCheck getSupplierCheck() {
        return supplierCheck;
    }

    public void setSupplierCheck(AiRecordEntityCheck supplierCheck) {
        this.supplierCheck = supplierCheck;
    }

    public List<AiRecordItemCheck> getItems() {
        return items;
    }

    public void setItems(List<AiRecordItemCheck> items) {
        this.items = items;
    }

    public boolean isCanApproveAndCreate() {
        return canApproveAndCreate;
    }

    public void setCanApproveAndCreate(boolean canApproveAndCreate) {
        this.canApproveAndCreate = canApproveAndCreate;
    }

    public List<String> getWarnings() {
        return warnings;
    }

    public void setWarnings(List<String> warnings) {
        this.warnings = warnings;
    }

    public static class AiRecordEntityCheck {

        private AiRecordStatus status;
        private UUID matchedId;
        private String matchedName;
        private String reason;
        private List<String> missingFields;
        private List<AiMatchCandidateResponse> candidates;

        public AiRecordEntityCheck() {
        }

        public AiRecordEntityCheck(
                AiRecordStatus status,
                UUID matchedId,
                String matchedName,
                String reason,
                List<String> missingFields,
                List<AiMatchCandidateResponse> candidates) {
            this.status = status;
            this.matchedId = matchedId;
            this.matchedName = matchedName;
            this.reason = reason;
            this.missingFields = missingFields;
            this.candidates = candidates;
        }

        public AiRecordStatus getStatus() {
            return status;
        }

        public void setStatus(AiRecordStatus status) {
            this.status = status;
        }

        public UUID getMatchedId() {
            return matchedId;
        }

        public void setMatchedId(UUID matchedId) {
            this.matchedId = matchedId;
        }

        public String getMatchedName() {
            return matchedName;
        }

        public void setMatchedName(String matchedName) {
            this.matchedName = matchedName;
        }

        public String getReason() {
            return reason;
        }

        public void setReason(String reason) {
            this.reason = reason;
        }

        public List<String> getMissingFields() {
            return missingFields;
        }

        public void setMissingFields(List<String> missingFields) {
            this.missingFields = missingFields;
        }

        public List<AiMatchCandidateResponse> getCandidates() {
            return candidates;
        }

        public void setCandidates(List<AiMatchCandidateResponse> candidates) {
            this.candidates = candidates;
        }
    }

    public static class AiRecordItemCheck {

        private int index;
        private AiRecordEntityCheck productCheck;

        public AiRecordItemCheck() {
        }

        public AiRecordItemCheck(int index, AiRecordEntityCheck productCheck) {
            this.index = index;
            this.productCheck = productCheck;
        }

        public int getIndex() {
            return index;
        }

        public void setIndex(int index) {
            this.index = index;
        }

        public AiRecordEntityCheck getProductCheck() {
            return productCheck;
        }

        public void setProductCheck(AiRecordEntityCheck productCheck) {
            this.productCheck = productCheck;
        }
    }
}
