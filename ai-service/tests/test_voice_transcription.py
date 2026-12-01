import json
import unittest

import httpx
from fastapi.testclient import TestClient

from app.config import settings
from app.main import app
from app.schemas.voice import VoiceTranscriptionResponse
from app.services.ai_provider import AIProviderError
from app.services.gemini_speech_provider import GeminiSpeechProvider
from app.services.speech_factory import get_speech_provider
from app.services.speech_provider import SpeechProvider


class StubSpeechProvider(SpeechProvider):
    def __init__(
        self,
        result: VoiceTranscriptionResponse | None = None,
        error: AIProviderError | None = None,
    ) -> None:
        self._result = result
        self._error = error

    async def transcribe(
        self,
        audio_bytes: bytes,
        mime_type: str,
        language_hint: str | None = None,
    ) -> VoiceTranscriptionResponse:
        if self._error is not None:
            raise self._error
        assert self._result is not None
        return self._result


class VoiceTranscriptionTests(unittest.TestCase):
    def tearDown(self) -> None:
        app.dependency_overrides.clear()

    def test_transcribes_valid_audio_file(self) -> None:
        app.dependency_overrides[get_speech_provider] = lambda: StubSpeechProvider(
            VoiceTranscriptionResponse(
                text="Sharma Traders se 50 bag cement 340 rupaye mein",
                detectedLanguage="hi",
                provider="gemini",
            )
        )
        client = TestClient(app)
        response = client.post(
            "/api/v1/voice/transcribe",
            files={"file": ("quote.wav", b"RIFF....WAVEfmt ", "audio/wav")},
        )

        self.assertEqual(response.status_code, 200)
        body = response.json()
        self.assertEqual(body["text"], "Sharma Traders se 50 bag cement 340 rupaye mein")
        self.assertEqual(body["detectedLanguage"], "hi")
        self.assertEqual(body["provider"], "gemini")

    def test_rejects_empty_audio_file(self) -> None:
        app.dependency_overrides[get_speech_provider] = lambda: StubSpeechProvider(
            VoiceTranscriptionResponse(text="unused", provider="gemini")
        )
        client = TestClient(app)
        response = client.post(
            "/api/v1/voice/transcribe",
            files={"file": ("empty.wav", b"", "audio/wav")},
        )
        self.assertEqual(response.status_code, 400)

    def test_rejects_unsupported_format(self) -> None:
        client = TestClient(app)
        response = client.post(
            "/api/v1/voice/transcribe",
            files={"file": ("notes.txt", b"hello", "text/plain")},
        )
        self.assertEqual(response.status_code, 400)

    def test_rejects_oversized_audio_file(self) -> None:
        oversized = b"0" * (settings.max_audio_size_bytes + 1)
        client = TestClient(app)
        response = client.post(
            "/api/v1/voice/transcribe",
            files={"file": ("big.mp3", oversized, "audio/mpeg")},
        )
        self.assertEqual(response.status_code, 413)


class GeminiSpeechProviderTests(unittest.IsolatedAsyncioTestCase):
    async def test_parses_odia_transcription_and_language(self) -> None:
        def handler(request: httpx.Request) -> httpx.Response:
            self.assertEqual(request.headers.get("x-goog-api-key"), "secret-key")
            payload = json.dumps({"text": "50 bag cement 340 tanka", "detectedLanguage": "or"})
            return httpx.Response(
                200,
                json={"candidates": [{"content": {"parts": [{"text": payload}]}}]},
            )

        provider = GeminiSpeechProvider(
            api_key="secret-key",
            model="gemini-2.5-flash",
            transport=httpx.MockTransport(handler),
        )
        result = await provider.transcribe(b"audio-bytes", "audio/wav")
        self.assertEqual(result.text, "50 bag cement 340 tanka")
        self.assertEqual(result.detectedLanguage, "or")
        self.assertEqual(result.provider, "gemini")

    async def test_handles_timeout(self) -> None:
        def handler(request: httpx.Request) -> httpx.Response:
            raise httpx.ReadTimeout("timeout", request=request)

        provider = GeminiSpeechProvider(
            api_key="secret-key",
            model="gemini-2.5-flash",
            transport=httpx.MockTransport(handler),
        )
        with self.assertRaises(AIProviderError) as ctx:
            await provider.transcribe(b"audio-bytes", "audio/wav")
        self.assertEqual(ctx.exception.status_code, 504)
