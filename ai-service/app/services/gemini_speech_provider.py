import base64
import json
from typing import Any

import httpx

from app.schemas.voice import VoiceTranscriptionResponse
from app.services.ai_provider import AIProviderError
from app.services.gemini_provider import GEMINI_BASE_URL
from app.services.speech_provider import SpeechProvider

TRANSCRIPTION_PROMPT = (
    "Transcribe the spoken audio verbatim. Support English, Hindi, Hinglish, and Odia. "
    "Do not translate or summarize. Preserve numbers, digit-by-digit phone numbers, "
    "quotation codes, product brands, grades, rupees, percentages, and units accurately. "
    "Return ONLY valid JSON with keys "
    '{"text": string, "detectedLanguage": string | null}.'
)


class GeminiSpeechProvider(SpeechProvider):
    """Gemini multimodal audio transcription implementation."""

    def __init__(
        self,
        api_key: str,
        model: str,
        timeout_seconds: float = 20.0,
        transport: httpx.AsyncBaseTransport | None = None,
    ) -> None:
        self._api_key = api_key.strip()
        self._model = model.strip()
        self._timeout_seconds = timeout_seconds
        self._transport = transport

    async def transcribe(
        self,
        audio_bytes: bytes,
        mime_type: str,
        language_hint: str | None = None,
    ) -> VoiceTranscriptionResponse:
        if not self._api_key:
            raise AIProviderError("Speech provider API key is not configured.", status_code=503)
        if not audio_bytes:
            raise AIProviderError("Audio file is empty.", status_code=400)

        prompt = TRANSCRIPTION_PROMPT
        if language_hint and language_hint.strip():
            prompt = f"{prompt} Language hint: {language_hint.strip()}."

        encoded_audio = base64.b64encode(audio_bytes).decode("ascii")
        url = f"{GEMINI_BASE_URL}/models/{self._model}:generateContent"
        payload: dict[str, Any] = {
            "contents": [
                {
                    "role": "user",
                    "parts": [
                        {"text": prompt},
                        {"inlineData": {"mimeType": mime_type, "data": encoded_audio}},
                    ],
                }
            ]
        }
        headers = {
            "Content-Type": "application/json",
            "x-goog-api-key": self._api_key,
        }

        try:
            async with httpx.AsyncClient(
                timeout=self._timeout_seconds,
                transport=self._transport,
            ) as client:
                response = await client.post(url, json=payload, headers=headers)
        except httpx.TimeoutException as exc:
            raise AIProviderError("Speech transcription request timed out.", status_code=504) from exc
        except httpx.RequestError as exc:
            raise AIProviderError("Unable to reach speech provider.", status_code=502) from exc

        if response.status_code >= 400:
            raise AIProviderError(
                f"Speech provider returned an error (HTTP {response.status_code}).",
                status_code=502,
            )

        return self._parse_response(response)

    def _parse_response(self, response: httpx.Response) -> VoiceTranscriptionResponse:
        try:
            data = response.json()
            candidates = data.get("candidates") or []
            parts = candidates[0]["content"]["parts"]
            raw_text = "".join(part.get("text", "") for part in parts).strip()
        except (ValueError, KeyError, IndexError, TypeError) as exc:
            raise AIProviderError(
                "Speech provider returned an unexpected response format.",
                status_code=502,
            ) from exc

        if not raw_text:
            raise AIProviderError("Speech provider returned an empty transcription.", status_code=502)

        cleaned = raw_text
        if cleaned.startswith("```"):
            lines = cleaned.splitlines()
            if len(lines) >= 2 and lines[0].startswith("```"):
                lines = lines[1:]
            if lines and lines[-1].strip() == "```":
                lines = lines[:-1]
            cleaned = "\n".join(lines).strip()

        try:
            parsed = json.loads(cleaned)
            text = str(parsed.get("text", "")).strip()
            detected_language = parsed.get("detectedLanguage")
            if detected_language is not None:
                detected_language = str(detected_language).strip() or None
        except ValueError:
            text = cleaned
            detected_language = None

        if not text:
            raise AIProviderError("Speech provider returned an empty transcription.", status_code=502)

        return VoiceTranscriptionResponse(
            text=text,
            detectedLanguage=detected_language,
            provider="gemini",
        )
