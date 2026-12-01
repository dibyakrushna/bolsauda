from typing import Any

import httpx

from app.config import settings


class BackendClientError(Exception):
    """Safe error raised when communicating with the Spring Boot backend fails."""

    def __init__(self, message: str, status_code: int = 502) -> None:
        super().__init__(message)
        self.message = message
        self.status_code = status_code


class BackendClient:
    """Reusable async REST client for Spring Boot backend endpoints."""

    def __init__(
        self,
        base_url: str = settings.backend_base_url,
        timeout_seconds: float = settings.backend_timeout_seconds,
        transport: httpx.AsyncBaseTransport | None = None,
    ) -> None:
        self._base_url = base_url.rstrip("/")
        self._timeout_seconds = timeout_seconds
        self._transport = transport

    async def get_businesses(self, jwt_token: str) -> list[dict[str, Any]]:
        return await self._get_list("/api/businesses", jwt_token)

    async def get_suppliers(self, jwt_token: str, business_id: str) -> list[dict[str, Any]]:
        if not business_id or not business_id.strip():
            raise BackendClientError("businessId is required.", status_code=400)
        return await self._get_list(
            "/api/suppliers",
            jwt_token,
            params={"businessId": business_id.strip()},
        )

    async def get_products(self, jwt_token: str, business_id: str) -> list[dict[str, Any]]:
        if not business_id or not business_id.strip():
            raise BackendClientError("businessId is required.", status_code=400)
        return await self._get_list(
            "/api/products",
            jwt_token,
            params={"businessId": business_id.strip()},
        )

    async def create_quotation(
        self,
        jwt_token: str,
        payload: dict[str, Any],
    ) -> dict[str, Any]:
        token = (jwt_token or "").strip()
        if not token:
            raise BackendClientError("Authentication token is required.", status_code=401)

        url = f"{self._base_url}/api/quotations"
        headers = {
            "Authorization": f"Bearer {token}",
            "Content-Type": "application/json",
            "Accept": "application/json",
        }

        try:
            async with httpx.AsyncClient(
                timeout=self._timeout_seconds,
                transport=self._transport,
            ) as client:
                response = await client.post(url, json=payload, headers=headers)
        except httpx.TimeoutException as exc:
            raise BackendClientError("Spring Boot backend request timed out.", status_code=504) from exc
        except httpx.RequestError as exc:
            raise BackendClientError("Unable to reach Spring Boot backend.", status_code=502) from exc

        if response.status_code == 401:
            raise BackendClientError("Authentication failed with backend.", status_code=401)
        if response.status_code == 403:
            raise BackendClientError("Access denied by backend for this resource.", status_code=403)
        if response.status_code in (400, 404, 409):
            message = self._extract_error_message(response)
            raise BackendClientError(message, status_code=response.status_code)
        if response.status_code >= 400:
            raise BackendClientError(
                f"Backend returned an error (HTTP {response.status_code}).",
                status_code=502,
            )

        try:
            body = response.json()
            data = body.get("data")
            if not isinstance(data, dict):
                raise ValueError("Expected object in ApiResponse.data")
            return data
        except (ValueError, AttributeError) as exc:
            raise BackendClientError(
                "Backend returned an unexpected response format.",
                status_code=502,
            ) from exc

    @staticmethod
    def _extract_error_message(response: httpx.Response) -> str:
        try:
            body = response.json()
            message = body.get("message")
            if isinstance(message, str) and message.strip():
                return message.strip()
        except ValueError:
            pass
        return f"Backend rejected request (HTTP {response.status_code})."

    async def _get_list(
        self,
        path: str,
        jwt_token: str,
        params: dict[str, str] | None = None,
    ) -> list[dict[str, Any]]:
        token = (jwt_token or "").strip()
        if not token:
            raise BackendClientError("Authentication token is required.", status_code=401)

        url = f"{self._base_url}{path}"
        headers = {
            "Authorization": f"Bearer {token}",
            "Accept": "application/json",
        }

        try:
            async with httpx.AsyncClient(
                timeout=self._timeout_seconds,
                transport=self._transport,
            ) as client:
                response = await client.get(url, headers=headers, params=params)
        except httpx.TimeoutException as exc:
            raise BackendClientError("Spring Boot backend request timed out.", status_code=504) from exc
        except httpx.RequestError as exc:
            raise BackendClientError("Unable to reach Spring Boot backend.", status_code=502) from exc

        if response.status_code == 401:
            raise BackendClientError("Authentication failed with backend.", status_code=401)
        if response.status_code == 403:
            raise BackendClientError("Access denied by backend for this resource.", status_code=403)
        if response.status_code >= 400:
            raise BackendClientError(
                f"Backend returned an error (HTTP {response.status_code}).",
                status_code=502,
            )

        try:
            body = response.json()
            data = body.get("data", [])
            if not isinstance(data, list):
                raise ValueError("Expected list in ApiResponse.data")
            return data
        except (ValueError, AttributeError) as exc:
            raise BackendClientError(
                "Backend returned an unexpected response format.",
                status_code=502,
            ) from exc


def get_backend_client() -> BackendClient:
    return BackendClient()
