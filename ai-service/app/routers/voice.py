from pathlib import Path

from fastapi import APIRouter, Depends, File, Form, HTTPException, UploadFile

from app.config import settings
from app.schemas.voice import VoiceTranscriptionResponse
from app.services.speech_factory import get_speech_provider
from app.services.speech_provider import SpeechProvider

router = APIRouter(prefix="/api/v1/voice", tags=["voice"])

ALLOWED_AUDIO_MIME_TYPES: dict[str, str] = {
    "audio/mpeg": "audio/mpeg",
    "audio/mp3": "audio/mpeg",
    "audio/wav": "audio/wav",
    "audio/x-wav": "audio/wav",
    "audio/wave": "audio/wav",
    "audio/webm": "audio/webm",
    "audio/ogg": "audio/ogg",
    "audio/mp4": "audio/mp4",
    "audio/m4a": "audio/mp4",
    "audio/x-m4a": "audio/mp4",
    "audio/flac": "audio/flac",
}

EXTENSION_TO_MIME_TYPE: dict[str, str] = {
    ".mp3": "audio/mpeg",
    ".wav": "audio/wav",
    ".webm": "audio/webm",
    ".ogg": "audio/ogg",
    ".m4a": "audio/mp4",
    ".mp4": "audio/mp4",
    ".flac": "audio/flac",
}


def _resolve_audio_mime_type(file: UploadFile) -> str:
    content_type = (file.content_type or "").split(";")[0].strip().lower()
    if content_type in ALLOWED_AUDIO_MIME_TYPES:
        return ALLOWED_AUDIO_MIME_TYPES[content_type]

    suffix = Path(file.filename or "").suffix.lower()
    if suffix in EXTENSION_TO_MIME_TYPE and content_type in ("", "application/octet-stream"):
        return EXTENSION_TO_MIME_TYPE[suffix]

    raise HTTPException(
        status_code=400,
        detail="Unsupported audio format. Supported formats: mp3, wav, m4a, webm, ogg, flac.",
    )


async def read_validated_audio(file: UploadFile) -> tuple[bytes, str]:
    mime_type = _resolve_audio_mime_type(file)
    audio_bytes = await file.read()

    if not audio_bytes:
        raise HTTPException(status_code=400, detail="Uploaded audio file is empty.")

    if len(audio_bytes) > settings.max_audio_size_bytes:
        raise HTTPException(
            status_code=413,
            detail="Audio file exceeds the maximum allowed size.",
        )

    return audio_bytes, mime_type


@router.post("/transcribe", response_model=VoiceTranscriptionResponse)
async def transcribe_voice(
    file: UploadFile = File(...),
    language_hint: str | None = Form(default=None),
    speech_provider: SpeechProvider = Depends(get_speech_provider),
) -> VoiceTranscriptionResponse:
    audio_bytes, mime_type = await read_validated_audio(file)
    return await speech_provider.transcribe(
        audio_bytes=audio_bytes,
        mime_type=mime_type,
        language_hint=language_hint,
    )
