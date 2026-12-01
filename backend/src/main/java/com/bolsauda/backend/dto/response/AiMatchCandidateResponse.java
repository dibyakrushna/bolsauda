package com.bolsauda.backend.dto.response;

import java.util.UUID;

/**
 * Candidate business entity considered during AI entity matching.
 */
public class AiMatchCandidateResponse {

    private UUID id;
    private String name;
    private double score;

    public AiMatchCandidateResponse() {
    }

    public AiMatchCandidateResponse(UUID id, String name, double score) {
        this.id = id;
        this.name = name;
        this.score = score;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public double getScore() {
        return score;
    }

    public void setScore(double score) {
        this.score = score;
    }
}
