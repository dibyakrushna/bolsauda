import re
from datetime import date
from decimal import Decimal
from enum import Enum

from pydantic import BaseModel, Field, field_validator, model_validator

from app.schemas.voice import VoiceTranscriptionResponse


class ProductUnit(str, Enum):
    BAG = "BAG"
    KG = "KG"
    GRAM = "GRAM"
    TON = "TON"
    QUINTAL = "QUINTAL"
    PIECE = "PIECE"
    BOX = "BOX"
    PACKET = "PACKET"
    LITRE = "LITRE"
    METER = "METER"
    CUBIC_FEET = "CUBIC_FEET"
    LOAD = "LOAD"


def _strip_optional(value: object) -> str | None:
    if value is None:
        return None
    cleaned = str(value).strip()
    return cleaned if cleaned else None


def _normalize_indian_phone(value: object) -> str | None:
    if value is None:
        return None
    raw = str(value).strip()
    if not raw:
        return None
    digits = re.sub(r"\D", "", raw)
    if not digits:
        return None
    if len(digits) == 12 and digits.startswith("91"):
        digits = digits[2:]
    elif len(digits) == 11 and digits.startswith("0"):
        digits = digits[1:]
    return digits


def _normalize_gst_percent(value: object) -> Decimal | None:
    if value is None:
        return None
    if isinstance(value, Decimal):
        dec = value
    elif isinstance(value, (int, float)):
        dec = Decimal(str(value))
    else:
        raw = str(value).strip().lower()
        if not raw or raw in {"null", "none", "unknown", "n/a"}:
            return None
        raw = re.sub(r"(?:%|percent|pct|gst)", "", raw).strip()
        if not raw:
            return None
        dec = Decimal(raw)

    if not dec.is_finite():
        raise ValueError("Percentage value must be finite")
    # Guard against fractional decimal representations like 0.18 meaning 18%
    if Decimal("0") < dec < Decimal("1"):
        dec = (dec * Decimal("100")).quantize(Decimal("0.01"))
    return dec


class QuotationExtractTextRequest(BaseModel):
    quotationText: str = Field(..., min_length=1, max_length=10000)

    @field_validator("quotationText")
    @classmethod
    def strip_quotation_text(cls, value: str) -> str:
        cleaned = value.strip()
        if not cleaned:
            raise ValueError("quotationText must not be blank")
        return cleaned


class ExtractedQuotationItem(BaseModel):
    productName: str = Field(..., min_length=1, max_length=150)
    category: str | None = Field(default=None, max_length=100)
    brand: str | None = Field(default=None, max_length=100)
    qualitySpecification: str | None = Field(default=None, max_length=200)
    quantity: Decimal | None = Field(default=None, gt=Decimal("0"))
    unit: ProductUnit | None = None
    unitPrice: Decimal | None = Field(default=None, ge=Decimal("0"))

    @field_validator("productName")
    @classmethod
    def strip_product_name(cls, value: str) -> str:
        cleaned = value.strip()
        if not cleaned:
            raise ValueError("productName must not be blank")
        return cleaned

    @field_validator("category", "brand", "qualitySpecification", mode="before")
    @classmethod
    def normalize_optional_item_strings(cls, value: object) -> str | None:
        return _strip_optional(value)

    @field_validator("quantity", "unitPrice")
    @classmethod
    def reject_non_finite_decimals(cls, value: Decimal | None) -> Decimal | None:
        if value is not None and not value.is_finite():
            raise ValueError("Numeric value must be finite")
        return value


class ExtractedQuotationResponse(BaseModel):
    supplierName: str | None = Field(default=None, max_length=150)
    proprietorName: str | None = Field(default=None, max_length=150)
    enterpriseName: str | None = Field(default=None, max_length=150)
    supplierPhone: str | None = Field(default=None, max_length=30)
    quotationNumber: str | None = Field(default=None, max_length=50)
    quotationDate: date | None = None
    expectedDeliveryDate: date | None = None
    transportCharge: Decimal | None = Field(default=None, ge=Decimal("0"))
    loadingCharge: Decimal | None = Field(default=None, ge=Decimal("0"))
    unloadingCharge: Decimal | None = Field(default=None, ge=Decimal("0"))
    otherCharges: Decimal | None = Field(default=None, ge=Decimal("0"))
    discountAmount: Decimal | None = Field(default=None, ge=Decimal("0"))
    gstPercent: Decimal | None = Field(default=None, ge=Decimal("0"), le=Decimal("100"))
    taxAmount: Decimal | None = Field(default=None, ge=Decimal("0"))
    paymentTerms: str | None = Field(default=None, max_length=200)
    validityDays: int | None = Field(default=None, ge=0)
    validityText: str | None = Field(default=None, max_length=150)
    notes: str | None = Field(default=None, max_length=1000)
    items: list[ExtractedQuotationItem] = Field(default_factory=list)
    warnings: list[str] = Field(default_factory=list)

    @field_validator(
        "supplierName",
        "proprietorName",
        "enterpriseName",
        "quotationNumber",
        "paymentTerms",
        "validityText",
        "notes",
        mode="before",
    )
    @classmethod
    def normalize_optional_header_strings(cls, value: object) -> str | None:
        return _strip_optional(value)

    @field_validator("supplierPhone", mode="before")
    @classmethod
    def normalize_supplier_phone(cls, value: object) -> str | None:
        return _normalize_indian_phone(value)

    @field_validator("gstPercent", mode="before")
    @classmethod
    def normalize_gst_percent(cls, value: object) -> Decimal | None:
        return _normalize_gst_percent(value)

    @field_validator(
        "transportCharge",
        "loadingCharge",
        "unloadingCharge",
        "otherCharges",
        "discountAmount",
        "taxAmount",
    )
    @classmethod
    def reject_non_finite_charges(cls, value: Decimal | None) -> Decimal | None:
        if value is not None and not value.is_finite():
            raise ValueError("Monetary value must be finite")
        return value

    @model_validator(mode="after")
    def validate_dates(self) -> "ExtractedQuotationResponse":
        if (
            self.quotationDate is not None
            and self.expectedDeliveryDate is not None
            and self.expectedDeliveryDate < self.quotationDate
        ):
            raise ValueError("expectedDeliveryDate cannot be before quotationDate")
        return self


class VoiceQuotationExtractionResponse(BaseModel):
    transcription: VoiceTranscriptionResponse
    quotation: ExtractedQuotationResponse
    warnings: list[str] = Field(default_factory=list)


class ConfirmedQuotationItemRequest(BaseModel):
    productId: str = Field(..., min_length=1)
    quantity: Decimal = Field(..., gt=Decimal("0"))
    unit: ProductUnit
    unitPrice: Decimal = Field(..., ge=Decimal("0"))
    notes: str | None = Field(default=None, max_length=500)

    @field_validator("quantity", "unitPrice")
    @classmethod
    def reject_non_finite_item_decimals(cls, value: Decimal) -> Decimal:
        if not value.is_finite():
            raise ValueError("Numeric value must be finite")
        return value


class ConfirmedQuotationSubmitRequest(BaseModel):
    confirmed: bool
    businessId: str = Field(..., min_length=1)
    supplierId: str = Field(..., min_length=1)
    quotationNumber: str | None = Field(default=None, max_length=50)
    quotationDate: date
    expectedDeliveryDate: date | None = None
    transportCharge: Decimal | None = Field(default=None, ge=Decimal("0"))
    otherCharges: Decimal | None = Field(default=None, ge=Decimal("0"))
    discountAmount: Decimal | None = Field(default=None, ge=Decimal("0"))
    notes: str | None = Field(default=None, max_length=1000)
    items: list[ConfirmedQuotationItemRequest] = Field(..., min_length=1)

    @field_validator("transportCharge", "otherCharges", "discountAmount")
    @classmethod
    def reject_non_finite_submit_charges(cls, value: Decimal | None) -> Decimal | None:
        if value is not None and not value.is_finite():
            raise ValueError("Monetary value must be finite")
        return value

    @model_validator(mode="after")
    def validate_confirmation_and_dates(self) -> "ConfirmedQuotationSubmitRequest":
        if not self.confirmed:
            raise ValueError("Explicit user confirmation (confirmed=true) is required before saving.")
        if (
            self.expectedDeliveryDate is not None
            and self.expectedDeliveryDate < self.quotationDate
        ):
            raise ValueError("expectedDeliveryDate cannot be before quotationDate")
        return self
