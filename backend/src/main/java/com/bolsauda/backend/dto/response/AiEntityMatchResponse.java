package com.bolsauda.backend.dto.response;

import java.util.List;
import java.util.UUID;

/**
 * Result of matching an extracted supplier or product name against business records.
 */
public class AiEntityMatchResponse {

    private String extractedName;
    private AiMatchStatus status;
    private UUID matchedId;
    private String matchedName;
    private double confidence;
    private boolean requiresManualSelection;
    private List<AiMatchCandidateResponse> candidates;

    public AiEntityMatchResponse() {
    }

    public AiEntityMatchResponse(
            String extractedName,
            AiMatchStatus status,
            UUID matchedId,
            String matchedName,
            double confidence,
            boolean requiresManualSelection,
            List<AiMatchCandidateResponse> candidates) {
        this.extractedName = extractedName;
        this.status = status;
        this.matchedId = matchedId;
        this.matchedName = matchedName;
        this.confidence = confidence;
        this.requiresManualSelection = requiresManualSelection;
        this.candidates = candidates;
    }

    public String getExtractedName() {
        return extractedName;
    }

    public void setExtractedName(String extractedName) {
        this.extractedName = extractedName;
    }

    public AiMatchStatus getStatus() {
        return status;
    }

    public void setStatus(AiMatchStatus status) {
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

    public double getConfidence() {
        return confidence;
    }

    public void setConfidence(double confidence) {
        this.confidence = confidence;
    }

    public boolean isRequiresManualSelection() {
        return requiresManualSelection;
    }

    public void setRequiresManualSelection(boolean requiresManualSelection) {
        this.requiresManualSelection = requiresManualSelection;
    }

    public List<AiMatchCandidateResponse> getCandidates() {
        return candidates;
    }

    public void setCandidates(List<AiMatchCandidateResponse> candidates) {
        this.candidates = candidates;
    }
}
