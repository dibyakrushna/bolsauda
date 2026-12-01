package com.bolsauda.backend.dto.response;

/**
 * Outcome of matching an AI-extracted supplier or product name against a business's records.
 */
public enum AiMatchStatus {
    MATCHED,
    AMBIGUOUS,
    UNMATCHED
}
