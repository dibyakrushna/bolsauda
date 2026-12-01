import json
import unittest

import httpx
from fastapi.testclient import TestClient

from app.main import app
from app.services.backend_client import BackendClient, get_backend_client


class ConfirmedQuotationSubmitTests(unittest.TestCase):
    def tearDown(self) -> None:
        app.dependency_overrides.clear()

    def test_rejects_unconfirmed_submission(self) -> None:
        client = TestClient(app)
        response = client.post(
            "/api/v1/quotations/confirm-submit",
            headers={"Authorization": "Bearer jwt-123"},
            json={
                "confirmed": False,
                "businessId": "biz-1",
                "supplierId": "sup-1",
                "quotationDate": "2026-11-30",
                "items": [
                    {"productId": "prod-1", "quantity": "50", "unit": "BAG", "unitPrice": "340.00"}
                ],
            },
        )
        self.assertEqual(response.status_code, 422)

    def test_submits_confirmed_quotation_to_spring_boot_and_returns_saved_response(self) -> None:
        captured_payload: dict = {}

        def handler(request: httpx.Request) -> httpx.Response:
            self.assertEqual(request.url.path, "/api/quotations")
            self.assertEqual(request.headers.get("Authorization"), "Bearer jwt-123")
            captured_payload.update(json.loads(request.content.decode("utf-8")))
            return httpx.Response(
                201,
                json={
                    "success": True,
                    "message": "Quotation created successfully",
                    "data": {
                        "id": "qt-1",
                        "businessId": "biz-1",
                        "supplierId": "sup-1",
                        "status": "DRAFT",
                        "subtotal": "17000.00",
                        "totalAmount": None,
                        "totalAmountComplete": False,
                    },
                },
            )

        app.dependency_overrides[get_backend_client] = lambda: BackendClient(
            base_url="http://backend:8080",
            transport=httpx.MockTransport(handler),
        )

        client = TestClient(app)
        response = client.post(
            "/api/v1/quotations/confirm-submit",
            headers={"Authorization": "Bearer jwt-123"},
            json={
                "confirmed": True,
                "businessId": "biz-1",
                "supplierId": "sup-1",
                "quotationDate": "2026-11-30",
                "transportCharge": None,
                "otherCharges": None,
                "items": [
                    {"productId": "prod-1", "quantity": "50", "unit": "BAG", "unitPrice": "340.00"}
                ],
            },
        )

        self.assertEqual(response.status_code, 200)
        self.assertNotIn("confirmed", captured_payload)
        self.assertIsNone(captured_payload["transportCharge"])
        body = response.json()
        self.assertEqual(body["id"], "qt-1")
        self.assertEqual(body["subtotal"], "17000.00")
        self.assertIsNone(body["totalAmount"])
        self.assertFalse(body["totalAmountComplete"])

    def test_rejects_missing_authorization_header(self) -> None:
        client = TestClient(app)
        response = client.post(
            "/api/v1/quotations/confirm-submit",
            json={
                "confirmed": True,
                "businessId": "biz-1",
                "supplierId": "sup-1",
                "quotationDate": "2026-11-30",
                "items": [
                    {"productId": "prod-1", "quantity": "50", "unit": "BAG", "unitPrice": "340.00"}
                ],
            },
        )
        self.assertEqual(response.status_code, 401)

    def test_propagates_spring_boot_403_and_504_failures(self) -> None:
        def handler_403(_request: httpx.Request) -> httpx.Response:
            return httpx.Response(403, json={"success": False, "message": "Access denied"})

        app.dependency_overrides[get_backend_client] = lambda: BackendClient(
            base_url="http://backend:8080",
            transport=httpx.MockTransport(handler_403),
        )
        client = TestClient(app)
        payload = {
            "confirmed": True,
            "businessId": "biz-other",
            "supplierId": "sup-1",
            "quotationDate": "2026-11-30",
            "items": [
                {"productId": "prod-1", "quantity": "50", "unit": "BAG", "unitPrice": "340.00"}
            ],
        }
        res_403 = client.post(
            "/api/v1/quotations/confirm-submit",
            headers={"Authorization": "Bearer jwt-123"},
            json=payload,
        )
        self.assertEqual(res_403.status_code, 403)

        def handler_timeout(request: httpx.Request) -> httpx.Response:
            raise httpx.ReadTimeout("timeout", request=request)

        app.dependency_overrides[get_backend_client] = lambda: BackendClient(
            base_url="http://backend:8080",
            transport=httpx.MockTransport(handler_timeout),
        )
        res_504 = client.post(
            "/api/v1/quotations/confirm-submit",
            headers={"Authorization": "Bearer jwt-123"},
            json=payload,
        )
        self.assertEqual(res_504.status_code, 504)
