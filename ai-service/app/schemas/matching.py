from enum import Enum

from pydantic import BaseModel, Field

from app.schemas.quotation import ExtractedQuotationItem, ExtractedQuotationResponse


class MatchStatus(str, Enum):
    MATCHED = "MATCHED"
    AMBIGUOUS = "AMBIGUOUS"
    UNMATCHED = "UNMATCHED"


class MatchCandidate(BaseModel):
    id: str
    name: str
    score: float = Field(..., ge=0.0, le=1.0)


class EntityMatchResult(BaseModel):
    extractedName: str | None = None
    status: MatchStatus
    matchedId: str | None = None
    matchedName: str | None = None
    confidence: float = Field(default=0.0, ge=0.0, le=1.0)
    requiresManualSelection: bool
    candidates: list[MatchCandidate] = Field(default_factory=list)


class MatchedQuotationItem(BaseModel):
    item: ExtractedQuotationItem
    productMatch: EntityMatchResult


class QuotationMatchRequest(BaseModel):
    businessId: str = Field(..., min_length=1)
    quotation: ExtractedQuotationResponse


class QuotationMatchResponse(BaseModel):
    businessId: str
    supplierMatch: EntityMatchResult
    items: list[MatchedQuotationItem]
    requiresManualSelection: bool
    warnings: list[str] = Field(default_factory=list)
