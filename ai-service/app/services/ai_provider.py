from abc import ABC, abstractmethod


class AIProviderError(Exception):
    """Safe, client-facing error raised when an AI provider call fails."""

    def __init__(self, message: str, status_code: int = 502) -> None:
        super().__init__(message)
        self.message = message
        self.status_code = status_code


class AIProvider(ABC):
    """Abstract interface for AI text/JSON generation providers."""

    @abstractmethod
    async def generate_text(
        self,
        prompt: str,
        system_instruction: str | None = None,
    ) -> str:
        """Generate a text response for the given prompt."""
