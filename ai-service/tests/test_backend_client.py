import unittest

import httpx

from app.services.backend_client import BackendClient, BackendClientError


class BackendClientTests(unittest.IsolatedAsyncioTestCase):
    async def test_fetches_businesses_with_bearer_jwt(self) -> None:
        def handler(request: httpx.Request) -> httpx.Response:
            self.assertEqual(request.url.path, "/api/businesses")
            self.assertEqual(request.headers.get("Authorization"), "Bearer jwt-abc")
            return httpx.Response(
                200,
                json={"success": True, "message": "ok", "data": [{"id": "b1", "businessName": "Asha Hardware"}]},
            )

        client = BackendClient(base_url="http://backend:8080", transport=httpx.MockTransport(handler))
        result = await client.get_businesses("jwt-abc")
        self.assertEqual(len(result), 1)
        self.assertEqual(result[0]["businessName"], "Asha Hardware")

    async def test_fetches_suppliers_and_products_with_business_id(self) -> None:
        seen_paths: list[str] = []

        def handler(request: httpx.Request) -> httpx.Response:
            seen_paths.append(str(request.url))
            return httpx.Response(200, json={"success": True, "message": "ok", "data": []})

        client = BackendClient(base_url="http://backend:8080", transport=httpx.MockTransport(handler))
        await client.get_suppliers("jwt-abc", "biz-1")
        await client.get_products("jwt-abc", "biz-1")

        self.assertIn("http://backend:8080/api/suppliers?businessId=biz-1", seen_paths)
        self.assertIn("http://backend:8080/api/products?businessId=biz-1", seen_paths)

    async def test_handles_401_and_403_without_leaking_jwt(self) -> None:
        secret_jwt = "secret-jwt-token-xyz"

        def handler_401(_request: httpx.Request) -> httpx.Response:
            return httpx.Response(401, json={"success": False, "message": "Unauthorized"})

        client_401 = BackendClient(base_url="http://backend:8080", transport=httpx.MockTransport(handler_401))
        with self.assertRaises(BackendClientError) as ctx_401:
            await client_401.get_businesses(secret_jwt)
        self.assertEqual(ctx_401.exception.status_code, 401)
        self.assertNotIn(secret_jwt, ctx_401.exception.message)

        def handler_403(_request: httpx.Request) -> httpx.Response:
            return httpx.Response(403, json={"success": False, "message": "Forbidden"})

        client_403 = BackendClient(base_url="http://backend:8080", transport=httpx.MockTransport(handler_403))
        with self.assertRaises(BackendClientError) as ctx_403:
            await client_403.get_suppliers(secret_jwt, "biz-2")
        self.assertEqual(ctx_403.exception.status_code, 403)

    async def test_handles_timeout_as_504(self) -> None:
        def handler(request: httpx.Request) -> httpx.Response:
            raise httpx.ReadTimeout("timeout", request=request)

        client = BackendClient(base_url="http://backend:8080", transport=httpx.MockTransport(handler))
        with self.assertRaises(BackendClientError) as ctx:
            await client.get_businesses("jwt-abc")
        self.assertEqual(ctx.exception.status_code, 504)
