import json
import unittest

import httpx

from app.config import Settings
from app.services.ai_factory import build_ai_provider
from app.services.ai_provider import AIProviderError
from app.services.gemini_provider import GeminiProvider


class GeminiProviderTests(unittest.IsolatedAsyncioTestCase):
    async def test_missing_api_key_raises_safe_error(self) -> None:
        provider = GeminiProvider(api_key="", model="gemini-2.5-flash")
        with self.assertRaises(AIProviderError) as ctx:
            await provider.generate_text("Hello")
        self.assertEqual(ctx.exception.status_code, 503)

    async def test_successful_generation(self) -> None:
        def handler(request: httpx.Request) -> httpx.Response:
            self.assertEqual(request.headers.get("x-goog-api-key"), "secret-key")
            body = {
                "candidates": [
                    {"content": {"parts": [{"text": "Hello from Gemini"}]}}
                ]
            }
            return httpx.Response(200, json=body)

        transport = httpx.MockTransport(handler)
        provider = GeminiProvider(
            api_key="secret-key",
            model="gemini-2.5-flash",
            transport=transport,
        )
        result = await provider.generate_text("Say hi", system_instruction="Be concise")
        self.assertEqual(result, "Hello from Gemini")

    async def test_timeout_raises_504_error(self) -> None:
        def handler(request: httpx.Request) -> httpx.Response:
            raise httpx.ReadTimeout("timed out", request=request)

        provider = GeminiProvider(
            api_key="secret-key",
            model="gemini-2.5-flash",
            transport=httpx.MockTransport(handler),
        )
        with self.assertRaises(AIProviderError) as ctx:
            await provider.generate_text("Hello")
        self.assertEqual(ctx.exception.status_code, 504)

    async def test_http_error_does_not_leak_api_key(self) -> None:
        secret = "super-secret-api-key-123"

        def handler(request: httpx.Request) -> httpx.Response:
            return httpx.Response(401, content=json.dumps({"error": "unauthorized"}).encode())

        provider = GeminiProvider(
            api_key=secret,
            model="gemini-2.5-flash",
            transport=httpx.MockTransport(handler),
        )
        with self.assertRaises(AIProviderError) as ctx:
            await provider.generate_text("Hello")
        self.assertEqual(ctx.exception.status_code, 502)
        self.assertNotIn(secret, ctx.exception.message)

    def test_factory_selects_gemini_and_rejects_unknown(self) -> None:
        gemini = build_ai_provider(Settings(ai_provider="gemini", gemini_api_key="k", gemini_model="m"))
        self.assertIsInstance(gemini, GeminiProvider)

        with self.assertRaises(AIProviderError):
            build_ai_provider(Settings(ai_provider="unknown"))
