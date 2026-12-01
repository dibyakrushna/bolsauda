from app.config import Settings, settings
from app.services.ai_provider import AIProvider, AIProviderError
from app.services.gemini_provider import GeminiProvider


def build_ai_provider(config: Settings) -> AIProvider:
    provider_name = config.ai_provider.strip().lower()
    if provider_name == "gemini":
        return GeminiProvider(
            api_key=config.gemini_api_key,
            model=config.gemini_model,
            timeout_seconds=config.ai_request_timeout_seconds,
        )
    raise AIProviderError(f"Unsupported AI provider: {config.ai_provider}", status_code=500)


def get_ai_provider() -> AIProvider:
    return build_ai_provider(settings)
