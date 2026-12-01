import os
from pathlib import Path
from dotenv import load_dotenv
from pydantic import BaseModel, ConfigDict, Field


def find_root_env(start_dir: Path | None = None, max_levels: int = 4) -> Path | None:
    """Locate the repository root .env file without requiring ai-service/.env."""
    current = (start_dir or Path(__file__).resolve().parent).resolve()
    for level, directory in enumerate((current, *current.parents)):
        if level > max_levels:
            break
        candidate = directory / ".env"
        if candidate.is_file():
            return candidate
    return None


ROOT_ENV_PATH = find_root_env()
if ROOT_ENV_PATH is not None:
    load_dotenv(dotenv_path=ROOT_ENV_PATH, override=False)


class Settings(BaseModel):
    """Centralized, typed configuration for the BolSauda AI service."""

    model_config = ConfigDict(frozen=True)

    app_name: str = "BolSauda AI Service"
    service_name: str = "ai-service"
    app_version: str = "0.1.0"
    environment: str = "development"
    host: str = "0.0.0.0"
    port: int = Field(default=8000, ge=1, le=65535)

    ai_provider: str = "gemini"
    speech_provider: str = "gemini"
    gemini_api_key: str = ""
    gemini_model: str = "gemini-3.5-flash-lite"
    ai_request_timeout_seconds: float = Field(default=20.0, gt=0)
    max_audio_file_size_mb: int = Field(default=10, gt=0)

    backend_base_url: str = "http://localhost:8080"
    backend_timeout_seconds: float = Field(default=10.0, gt=0)

    @property
    def max_audio_size_bytes(self) -> int:
        return self.max_audio_file_size_mb * 1024 * 1024

    @classmethod
    def from_env(cls) -> "Settings":
        return cls(
            app_name=os.getenv("APP_NAME", "BolSauda AI Service"),
            service_name=os.getenv("SERVICE_NAME", "ai-service"),
            app_version=os.getenv("APP_VERSION", "0.1.0"),
            environment=os.getenv("APP_ENV", "development"),
            host=os.getenv("HOST", "0.0.0.0"),
            port=int(os.getenv("PORT") or os.getenv("AI_SERVICE_PORT") or "8000"),
            ai_provider=os.getenv("AI_PROVIDER", "gemini"),
            speech_provider=os.getenv("SPEECH_PROVIDER", "gemini"),
            gemini_api_key=os.getenv("GEMINI_API_KEY", ""),
            gemini_model=os.getenv("GEMINI_MODEL", "gemini-3.5-flash-lite"),
            ai_request_timeout_seconds=float(os.getenv("AI_REQUEST_TIMEOUT_SECONDS", "20.0")),
            max_audio_file_size_mb=int(os.getenv("MAX_AUDIO_FILE_SIZE_MB", "10")),
            backend_base_url=os.getenv("BACKEND_BASE_URL", "http://localhost:8080"),
            backend_timeout_seconds=float(os.getenv("BACKEND_TIMEOUT_SECONDS", "10.0")),
        )

    def __repr__(self) -> str:
        masked_key = "***" if self.gemini_api_key else ""
        return (
            f"Settings(app_name={self.app_name!r}, service_name={self.service_name!r}, "
            f"environment={self.environment!r}, host={self.host!r}, port={self.port!r}, "
            f"ai_provider={self.ai_provider!r}, speech_provider={self.speech_provider!r}, "
            f"gemini_api_key={masked_key!r}, gemini_model={self.gemini_model!r}, "
            f"ai_request_timeout_seconds={self.ai_request_timeout_seconds!r}, "
            f"max_audio_file_size_mb={self.max_audio_file_size_mb!r}, "
            f"backend_base_url={self.backend_base_url!r}, "
            f"backend_timeout_seconds={self.backend_timeout_seconds!r})"
        )

    def __str__(self) -> str:
        return self.__repr__()


settings = Settings.from_env()
