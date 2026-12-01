package com.bolsauda.backend.service.impl;

import com.bolsauda.backend.dto.response.AiEntityMatchResponse;
import com.bolsauda.backend.dto.response.AiExtractedQuotationItemResponse;
import com.bolsauda.backend.dto.response.AiExtractedQuotationResponse;
import com.bolsauda.backend.dto.response.AiMatchCandidateResponse;
import com.bolsauda.backend.dto.response.AiMatchStatus;
import com.bolsauda.backend.dto.response.AiMatchedQuotationItemResponse;
import com.bolsauda.backend.dto.response.AiQuotationMatchResponse;
import com.bolsauda.backend.dto.response.ProductResponse;
import com.bolsauda.backend.dto.response.SupplierResponse;
import com.bolsauda.backend.entity.Business;
import com.bolsauda.backend.security.BusinessAccessService;
import com.bolsauda.backend.service.AiEntityMatchingService;
import com.bolsauda.backend.service.ProductService;
import com.bolsauda.backend.service.SupplierService;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Business-scoped entity matching service that resolves AI-extracted supplier and product names
 * against the authenticated user's authorized business records.
 */
@Service
@Transactional(readOnly = true)
public class AiEntityMatchingServiceImpl implements AiEntityMatchingService {

    private static final double MATCH_THRESHOLD = 0.72;
    private static final double AMBIGUITY_MARGIN = 0.12;
    private static final double SUGGESTION_THRESHOLD = 0.45;
    private static final double CONTAINMENT_FLOOR = 0.80;
    private static final int MAX_SUGGESTIONS = 3;
    private static final int MAX_AMBIGUOUS_CANDIDATES = 5;

    private final BusinessAccessService businessAccessService;
    private final SupplierService supplierService;
    private final ProductService productService;

    public AiEntityMatchingServiceImpl(
            BusinessAccessService businessAccessService,
            SupplierService supplierService,
            ProductService productService) {
        this.businessAccessService = businessAccessService;
        this.supplierService = supplierService;
        this.productService = productService;
    }

    @Override
    public AiQuotationMatchResponse matchQuotationEntities(
            UUID businessId,
            AiExtractedQuotationResponse quotation) {
        if (businessId == null) {
            throw new IllegalArgumentException("Business ID is required");
        }
        if (quotation == null) {
            throw new IllegalArgumentException("Extracted quotation is required");
        }

        Business authorizedBusiness = businessAccessService.getAuthorizedBusiness(businessId);
        UUID authorizedBusinessId = authorizedBusiness.getId();

        List<NamedEntity> suppliers = toSupplierEntities(
                authorizedBusinessId,
                supplierService.getSuppliersByBusiness(authorizedBusinessId));
        List<NamedEntity> products = toProductEntities(
                authorizedBusinessId,
                productService.getProductsByBusiness(authorizedBusinessId));

        AiEntityMatchResponse supplierMatch = matchEntity(quotation.getSupplierName(), suppliers);

        List<String> warnings = new ArrayList<>();
        appendMatchWarning(warnings, "Supplier", supplierMatch);

        List<AiMatchedQuotationItemResponse> matchedItems = new ArrayList<>();
        boolean anyItemNeedsSelection = false;
        List<AiExtractedQuotationItemResponse> items =
                quotation.getItems() != null ? quotation.getItems() : List.of();

        for (AiExtractedQuotationItemResponse item : items) {
            AiEntityMatchResponse productMatch = matchEntity(item.getProductName(), products);
            if (productMatch.isRequiresManualSelection()) {
                anyItemNeedsSelection = true;
            }
            appendMatchWarning(warnings, "Product", productMatch);
            matchedItems.add(new AiMatchedQuotationItemResponse(item, productMatch));
        }

        boolean requiresManualSelection = supplierMatch.isRequiresManualSelection() || anyItemNeedsSelection;
        return new AiQuotationMatchResponse(
                authorizedBusinessId,
                supplierMatch,
                matchedItems,
                requiresManualSelection,
                warnings);
    }

    private List<NamedEntity> toSupplierEntities(UUID businessId, List<SupplierResponse> suppliers) {
        if (suppliers == null) {
            return List.of();
        }
        return suppliers.stream()
                .filter(s -> s.getId() != null
                        && businessId.equals(s.getBusinessId())
                        && Boolean.TRUE.equals(s.getActive())
                        && s.getSupplierName() != null
                        && !s.getSupplierName().isBlank())
                .map(s -> new NamedEntity(s.getId(), s.getSupplierName()))
                .toList();
    }

    private List<NamedEntity> toProductEntities(UUID businessId, List<ProductResponse> products) {
        if (products == null) {
            return List.of();
        }
        return products.stream()
                .filter(p -> p.getId() != null
                        && businessId.equals(p.getBusinessId())
                        && Boolean.TRUE.equals(p.getActive())
                        && p.getProductName() != null
                        && !p.getProductName().isBlank())
                .map(p -> new NamedEntity(p.getId(), p.getProductName()))
                .toList();
    }

    private AiEntityMatchResponse matchEntity(String extractedName, List<NamedEntity> records) {
        if (extractedName == null || extractedName.isBlank()) {
            return new AiEntityMatchResponse(
                    extractedName,
                    AiMatchStatus.UNMATCHED,
                    null,
                    null,
                    0.0,
                    true,
                    List.of());
        }

        String normalizedQuery = normalize(extractedName);
        List<AiMatchCandidateResponse> exactMatches = records.stream()
                .filter(record -> normalize(record.name()).equals(normalizedQuery))
                .map(record -> new AiMatchCandidateResponse(record.id(), record.name(), 1.0))
                .toList();

        if (exactMatches.size() == 1) {
            AiMatchCandidateResponse winner = exactMatches.get(0);
            return new AiEntityMatchResponse(
                    extractedName,
                    AiMatchStatus.MATCHED,
                    winner.getId(),
                    winner.getName(),
                    1.0,
                    false,
                    List.of(winner));
        }

        if (exactMatches.size() > 1) {
            return new AiEntityMatchResponse(
                    extractedName,
                    AiMatchStatus.AMBIGUOUS,
                    null,
                    null,
                    1.0,
                    true,
                    exactMatches);
        }

        List<AiMatchCandidateResponse> scored = records.stream()
                .map(record -> new AiMatchCandidateResponse(
                        record.id(),
                        record.name(),
                        similarity(extractedName, record.name())))
                .sorted(Comparator.comparingDouble(AiMatchCandidateResponse::getScore).reversed())
                .toList();

        List<AiMatchCandidateResponse> strongCandidates = scored.stream()
                .filter(candidate -> candidate.getScore() >= MATCH_THRESHOLD)
                .toList();

        if (strongCandidates.isEmpty()) {
            List<AiMatchCandidateResponse> suggestions = scored.stream()
                    .filter(candidate -> candidate.getScore() >= SUGGESTION_THRESHOLD)
                    .limit(MAX_SUGGESTIONS)
                    .toList();
            double topConfidence = suggestions.isEmpty() ? 0.0 : suggestions.get(0).getScore();
            return new AiEntityMatchResponse(
                    extractedName,
                    AiMatchStatus.UNMATCHED,
                    null,
                    null,
                    topConfidence,
                    true,
                    suggestions);
        }

        if (strongCandidates.size() == 1
                || (strongCandidates.get(0).getScore() - strongCandidates.get(1).getScore()) >= AMBIGUITY_MARGIN) {
            AiMatchCandidateResponse winner = strongCandidates.get(0);
            return new AiEntityMatchResponse(
                    extractedName,
                    AiMatchStatus.MATCHED,
                    winner.getId(),
                    winner.getName(),
                    winner.getScore(),
                    false,
                    strongCandidates.stream().limit(MAX_SUGGESTIONS).toList());
        }

        return new AiEntityMatchResponse(
                extractedName,
                AiMatchStatus.AMBIGUOUS,
                null,
                null,
                strongCandidates.get(0).getScore(),
                true,
                strongCandidates.stream().limit(MAX_AMBIGUOUS_CANDIDATES).toList());
    }

    private void appendMatchWarning(
            List<String> warnings,
            String entityLabel,
            AiEntityMatchResponse match) {
        if (match.getStatus() == AiMatchStatus.AMBIGUOUS) {
            warnings.add(entityLabel + " '" + match.getExtractedName()
                    + "' matched multiple records; manual selection required.");
        } else if (match.getStatus() == AiMatchStatus.UNMATCHED) {
            String labelName = (match.getExtractedName() != null && !match.getExtractedName().isBlank())
                    ? "'" + match.getExtractedName() + "'"
                    : "value";
            warnings.add(entityLabel + " " + labelName
                    + " did not match an existing business record; manual selection required.");
        }
    }

    private String normalize(String text) {
        return String.join(" ", text.trim().toLowerCase(Locale.ROOT).split("\\s+"));
    }

    private double similarity(String query, String candidate) {
        String q = normalize(query);
        String c = normalize(candidate);
        if (q.isEmpty() || c.isEmpty()) {
            return 0.0;
        }
        if (q.equals(c)) {
            return 1.0;
        }
        int maxLen = Math.max(q.length(), c.length());
        int distance = levenshteinDistance(q, c);
        double ratio = 1.0 - ((double) distance / maxLen);
        if (q.contains(c) || c.contains(q)) {
            ratio = Math.max(ratio, CONTAINMENT_FLOOR);
        }
        return Math.round(ratio * 10000.0) / 10000.0;
    }

    private int levenshteinDistance(String left, String right) {
        int[] prev = new int[right.length() + 1];
        int[] curr = new int[right.length() + 1];
        for (int j = 0; j <= right.length(); j++) {
            prev[j] = j;
        }
        for (int i = 1; i <= left.length(); i++) {
            curr[0] = i;
            for (int j = 1; j <= right.length(); j++) {
                int cost = left.charAt(i - 1) == right.charAt(j - 1) ? 0 : 1;
                curr[j] = Math.min(
                        Math.min(curr[j - 1] + 1, prev[j] + 1),
                        prev[j - 1] + cost);
            }
            int[] temp = prev;
            prev = curr;
            curr = temp;
        }
        return prev[right.length()];
    }

    private record NamedEntity(UUID id, String name) {
    }
}
