from difflib import SequenceMatcher
from typing import Any

from app.schemas.matching import (
    EntityMatchResult,
    MatchCandidate,
    MatchedQuotationItem,
    MatchStatus,
    QuotationMatchResponse,
)
from app.schemas.quotation import ExtractedQuotationResponse
from app.services.backend_client import BackendClient

MATCH_THRESHOLD = 0.72
AMBIGUITY_MARGIN = 0.12
SUGGESTION_THRESHOLD = 0.45


def _normalize(text: str) -> str:
    return " ".join(text.strip().lower().split())


def _similarity(query: str, candidate: str) -> float:
    q = _normalize(query)
    c = _normalize(candidate)
    if not q or not c:
        return 0.0
    if q == c:
        return 1.0
    ratio = SequenceMatcher(None, q, c).ratio()
    if q in c or c in q:
        ratio = max(ratio, 0.80)
    return round(ratio, 4)


def match_entity(
    extracted_name: str | None,
    records: list[dict[str, Any]],
    name_key: str,
) -> EntityMatchResult:
    if not extracted_name or not extracted_name.strip():
        return EntityMatchResult(
            extractedName=extracted_name,
            status=MatchStatus.UNMATCHED,
            matchedId=None,
            matchedName=None,
            confidence=0.0,
            requiresManualSelection=True,
            candidates=[],
        )

    active_records = [r for r in records if r.get("active", True)]
    normalized_query = _normalize(extracted_name)

    exact_matches = [
        MatchCandidate(
            id=str(r["id"]),
            name=str(r[name_key]),
            score=1.0,
        )
        for r in active_records
        if _normalize(str(r.get(name_key, ""))) == normalized_query
    ]
    if len(exact_matches) == 1:
        winner = exact_matches[0]
        return EntityMatchResult(
            extractedName=extracted_name,
            status=MatchStatus.MATCHED,
            matchedId=winner.id,
            matchedName=winner.name,
            confidence=1.0,
            requiresManualSelection=False,
            candidates=[winner],
        )
    if len(exact_matches) > 1:
        return EntityMatchResult(
            extractedName=extracted_name,
            status=MatchStatus.AMBIGUOUS,
            matchedId=None,
            matchedName=None,
            confidence=1.0,
            requiresManualSelection=True,
            candidates=exact_matches,
        )

    scored = [
        MatchCandidate(
            id=str(r["id"]),
            name=str(r[name_key]),
            score=_similarity(extracted_name, str(r.get(name_key, ""))),
        )
        for r in active_records
        if r.get(name_key)
    ]
    scored.sort(key=lambda c: c.score, reverse=True)

    strong = [c for c in scored if c.score >= MATCH_THRESHOLD]
    if not strong:
        suggestions = [c for c in scored if c.score >= SUGGESTION_THRESHOLD][:3]
        return EntityMatchResult(
            extractedName=extracted_name,
            status=MatchStatus.UNMATCHED,
            matchedId=None,
            matchedName=None,
            confidence=scored[0].score if scored else 0.0,
            requiresManualSelection=True,
            candidates=suggestions,
        )

    top = strong[0]
    if len(strong) == 1 or (top.score - strong[1].score) >= AMBIGUITY_MARGIN:
        return EntityMatchResult(
            extractedName=extracted_name,
            status=MatchStatus.MATCHED,
            matchedId=top.id,
            matchedName=top.name,
            confidence=top.score,
            requiresManualSelection=False,
            candidates=strong[:3],
        )

    ambiguous_candidates = [
        c for c in strong if (top.score - c.score) < AMBIGUITY_MARGIN
    ]
    return EntityMatchResult(
        extractedName=extracted_name,
        status=MatchStatus.AMBIGUOUS,
        matchedId=None,
        matchedName=None,
        confidence=top.score,
        requiresManualSelection=True,
        candidates=ambiguous_candidates,
    )


class EntityMatcher:
    """Matches AI-extracted supplier and product names against Spring Boot records."""

    def __init__(self, backend_client: BackendClient) -> None:
        self._backend_client = backend_client

    async def match_quotation(
        self,
        jwt_token: str,
        business_id: str,
        quotation: ExtractedQuotationResponse,
    ) -> QuotationMatchResponse:
        suppliers = await self._backend_client.get_suppliers(jwt_token, business_id)
        products = await self._backend_client.get_products(jwt_token, business_id)

        supplier_match = match_entity(quotation.supplierName, suppliers, "supplierName")
        warnings = list(quotation.warnings)
        if supplier_match.status == MatchStatus.AMBIGUOUS:
            warnings.append(
                f"Supplier '{quotation.supplierName}' matched multiple records; manual selection is required."
            )
        elif supplier_match.status == MatchStatus.UNMATCHED:
            warnings.append(
                f"Supplier '{quotation.supplierName or ''}' could not be matched; manual selection is required."
            )

        matched_items: list[MatchedQuotationItem] = []
        for item in quotation.items:
            product_match = match_entity(item.productName, products, "productName")
            if product_match.status == MatchStatus.AMBIGUOUS:
                warnings.append(
                    f"Product '{item.productName}' matched multiple records; manual selection is required."
                )
            elif product_match.status == MatchStatus.UNMATCHED:
                warnings.append(
                    f"Product '{item.productName}' could not be matched; manual selection is required."
                )
            matched_items.append(MatchedQuotationItem(item=item, productMatch=product_match))

        requires_manual = supplier_match.requiresManualSelection or any(
            m.productMatch.requiresManualSelection for m in matched_items
        )

        return QuotationMatchResponse(
            businessId=business_id,
            supplierMatch=supplier_match,
            items=matched_items,
            requiresManualSelection=requires_manual,
            warnings=warnings,
        )
