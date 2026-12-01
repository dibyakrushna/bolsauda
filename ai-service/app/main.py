from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse
from pydantic import BaseModel

from app.config import settings
from app.routers.quotations import router as quotations_router
from app.routers.voice import router as voice_router
from app.services.ai_provider import AIProviderError
from app.services.backend_client import BackendClientError

app = FastAPI(
    title=settings.app_name,
    version=settings.app_version,
    description="AI and voice processing only; no business-data access.",
)


@app.exception_handler(AIProviderError)
async def ai_provider_error_handler(
    _request: Request,
    exc: AIProviderError,
) -> JSONResponse:
    return JSONResponse(status_code=exc.status_code, content={"detail": exc.message})


@app.exception_handler(BackendClientError)
async def backend_client_error_handler(
    _request: Request,
    exc: BackendClientError,
) -> JSONResponse:
    return JSONResponse(status_code=exc.status_code, content={"detail": exc.message})


class HealthResponse(BaseModel):
    status: str
    service: str
    version: str
    environment: str


@app.get("/health", response_model=HealthResponse, tags=["operations"])
async def health() -> HealthResponse:
    return HealthResponse(
        status="UP",
        service=settings.service_name,
        version=settings.app_version,
        environment=settings.environment,
    )


app.include_router(quotations_router)
app.include_router(voice_router)
