from pydantic import BaseModel


class VoiceTranscriptionResponse(BaseModel):
    text: str
    detectedLanguage: str | None = None
    provider: str
