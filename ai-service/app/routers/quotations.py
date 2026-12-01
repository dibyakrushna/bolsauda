from typing import Any

from fastapi import APIRouter, Depends, File, Form, Header, HTTPException, UploadFile

from app.routers.voice import read_validated_audio
from app.schemas.matching import QuotationMatchRequest, QuotationMatchResponse
from app.schemas.quotation import (
    ConfirmedQuotationSubmitRequest,
    ExtractedQuotationResponse,
    QuotationExtractTextRequest,
    VoiceQuotationExtractionResponse,
)
from app.services.ai_factory import get_ai_provider
from app.services.ai_provider import AIProvider
from app.services.backend_client import BackendClient, get_backend_client
from app.services.entity_matcher import EntityMatcher
from app.services.quotation_extractor import QuotationExtractor
from app.services.speech_factory import get_speech_provider
from app.services.speech_provider import SpeechProvider

router = APIRouter(prefix="/api/v1/quotations", tags=["quotations"])


def _extract_bearer_token(authorization: str | None) -> str:
    if not authorization or not authorization.startswith("Bearer "):
        raise HTTPException(status_code=401, detail="Missing or invalid Authorization header.")
    token = authorization[len("Bearer ") :].strip()
    if not token:
        raise HTTPException(status_code=401, detail="Missing Bearer token.")
    return token


@router.post("/extract-text", response_model=ExtractedQuotationResponse)
async def extract_quotation_from_text(
    request: QuotationExtractTextRequest,
    ai_provider: AIProvider = Depends(get_ai_provider),
) -> ExtractedQuotationResponse:
    extractor = QuotationExtractor(ai_provider)
    return await extractor.extract_from_text(request.quotationText)


@router.post("/extract-voice", response_model=VoiceQuotationExtractionResponse)
async def extract_quotation_from_voice(
    file: UploadFile = File(...),
    language_hint: str | None = Form(default=None),
    speech_provider: SpeechProvider = Depends(get_speech_provider),
    ai_provider: AIProvider = Depends(get_ai_provider),
) -> VoiceQuotationExtractionResponse:
    audio_bytes, mime_type = await read_validated_audio(file)
    transcription = await speech_provider.transcribe(
        audio_bytes=audio_bytes,
        mime_type=mime_type,
        language_hint=language_hint,
    )
    extracted = await QuotationExtractor(ai_provider).extract_from_text(transcription.text)
    return VoiceQuotationExtractionResponse(
        transcription=transcription,
        quotation=extracted,
        warnings=extracted.warnings,
    )


@router.post("/match-entities", response_model=QuotationMatchResponse)
async def match_quotation_entities(
    request: QuotationMatchRequest,
    authorization: str | None = Header(default=None),
    backend_client: BackendClient = Depends(get_backend_client),
) -> QuotationMatchResponse:
    jwt_token = _extract_bearer_token(authorization)
    matcher = EntityMatcher(backend_client)
    return await matcher.match_quotation(
        jwt_token=jwt_token,
        business_id=request.businessId,
        quotation=request.quotation,
    )


@router.post("/confirm-submit")
async def confirm_and_submit_quotation(
    request: ConfirmedQuotationSubmitRequest,
    authorization: str | None = Header(default=None),
    backend_client: BackendClient = Depends(get_backend_client),
) -> dict[str, Any]:
    jwt_token = _extract_bearer_token(authorization)
    payload = request.model_dump(mode="json", exclude={"confirmed"})
    return await backend_client.create_quotation(jwt_token=jwt_token, payload=payload)
