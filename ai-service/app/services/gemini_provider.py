from typing import Any

import httpx

from app.services.ai_provider import AIProvider, AIProviderError

GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/v1beta"


class GeminiProvider(AIProvider):
    """Gemini REST API implementation of AIProvider."""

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

    async def generate_text(
        self,
        prompt: str,
        system_instruction: str | None = None,
    ) -> str:
        if not self._api_key:
            raise AIProviderError("AI provider API key is not configured.", status_code=503)
        if not self._model:
            raise AIProviderError("AI model name is not configured.", status_code=503)
        if not prompt or not prompt.strip():
            raise AIProviderError("Prompt must not be empty.", status_code=400)

        url = f"{GEMINI_BASE_URL}/models/{self._model}:generateContent"
        payload: dict[str, Any] = {
            "contents": [{"role": "user", "parts": [{"text": prompt}]}],
        }
        if system_instruction and system_instruction.strip():
            payload["systemInstruction"] = {
                "parts": [{"text": system_instruction.strip()}]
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
            raise AIProviderError("AI provider request timed out.", status_code=504) from exc
        except httpx.RequestError as exc:
            raise AIProviderError("Unable to reach AI provider.", status_code=502) from exc

        if response.status_code >= 400:
            raise AIProviderError(
                f"AI provider returned an error (HTTP {response.status_code}).",
                status_code=502,
            )

        return self._extract_text(response)

    def _extract_text(self, response: httpx.Response) -> str:
        try:
            data = response.json()
            candidates = data.get("candidates") or []
            parts = candidates[0]["content"]["parts"]
            text = "".join(part.get("text", "") for part in parts).strip()
        except (ValueError, KeyError, IndexError, TypeError) as exc:
            raise AIProviderError(
                "AI provider returned an unexpected response format.",
                status_code=502,
            ) from exc

        if not text:
            raise AIProviderError("AI provider returned an empty response.", status_code=502)
        return text
