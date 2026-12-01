from app.config import Settings, settings
from app.services.ai_provider import AIProviderError
from app.services.gemini_speech_provider import GeminiSpeechProvider
from app.services.speech_provider import SpeechProvider


def build_speech_provider(config: Settings) -> SpeechProvider:
    provider_name = config.speech_provider.strip().lower()
    if provider_name == "gemini":
        return GeminiSpeechProvider(
            api_key=config.gemini_api_key,
            model=config.gemini_model,
            timeout_seconds=config.ai_request_timeout_seconds,
        )
    raise AIProviderError(
        f"Unsupported speech provider: {config.speech_provider}",
        status_code=500,
    )


def get_speech_provider() -> SpeechProvider:
    return build_speech_provider(settings)
