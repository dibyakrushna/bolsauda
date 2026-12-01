from pathlib import Path

import pytest
from pydantic import ValidationError

from app.config import ROOT_ENV_PATH, Settings, find_root_env


def test_root_env_file_is_discovered_at_repository_root():
    assert ROOT_ENV_PATH is not None
    assert ROOT_ENV_PATH.name == ".env"
    assert ROOT_ENV_PATH.parent.name == "bolsauda"


def test_find_root_env_returns_none_when_missing(tmp_path: Path):
    nested = tmp_path / "a" / "b"
    nested.mkdir(parents=True)
    assert find_root_env(start_dir=nested, max_levels=1) is None


def test_settings_from_env_loads_typed_values(monkeypatch):
    monkeypatch.setenv("HOST", "127.0.0.1")
    monkeypatch.setenv("PORT", "8010")
    monkeypatch.setenv("AI_PROVIDER", "gemini")
    monkeypatch.setenv("SPEECH_PROVIDER", "gemini")
    monkeypatch.setenv("GEMINI_API_KEY", "test-secret-value")
    monkeypatch.setenv("GEMINI_MODEL", "gemini-2.5-flash")
    monkeypatch.setenv("AI_REQUEST_TIMEOUT_SECONDS", "25.5")
    monkeypatch.setenv("MAX_AUDIO_FILE_SIZE_MB", "15")
    monkeypatch.setenv("BACKEND_BASE_URL", "http://backend:8080")
    monkeypatch.setenv("BACKEND_TIMEOUT_SECONDS", "12.0")

    loaded = Settings.from_env()

    assert loaded.host == "127.0.0.1"
    assert loaded.port == 8010
    assert loaded.ai_provider == "gemini"
    assert loaded.speech_provider == "gemini"
    assert loaded.gemini_api_key == "test-secret-value"
    assert loaded.gemini_model == "gemini-2.5-flash"
    assert loaded.ai_request_timeout_seconds == 25.5
    assert loaded.max_audio_size_bytes == 15 * 1024 * 1024
    assert loaded.backend_base_url == "http://backend:8080"
    assert loaded.backend_timeout_seconds == 12.0
    assert "test-secret-value" not in repr(loaded)
    assert "test-secret-value" not in str(loaded)


def test_settings_rejects_invalid_numeric_bounds(monkeypatch):
    monkeypatch.setenv("PORT", "70000")
    with pytest.raises(ValidationError):
        Settings.from_env()
