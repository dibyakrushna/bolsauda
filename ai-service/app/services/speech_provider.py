from abc import ABC, abstractmethod

from app.schemas.voice import VoiceTranscriptionResponse


class SpeechProvider(ABC):
    """Abstract interface for speech-to-text transcription providers."""

    @abstractmethod
    async def transcribe(
        self,
        audio_bytes: bytes,
        mime_type: str,
        language_hint: str | None = None,
    ) -> VoiceTranscriptionResponse:
        """Transcribe audio bytes into text and optional detected language."""
