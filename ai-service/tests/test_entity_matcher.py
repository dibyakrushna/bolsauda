import unittest

import httpx
from fastapi.testclient import TestClient

from app.main import app
from app.schemas.matching import MatchStatus
from app.services.backend_client import BackendClient, get_backend_client


class EntityMatcherTests(unittest.TestCase):
    def tearDown(self) -> None:
        app.dependency_overrides.clear()

    def test_exact_match_returns_matched_ids(self) -> None:
        def handler(request: httpx.Request) -> httpx.Response:
            if request.url.path == "/api/suppliers":
                return httpx.Response(
                    200,
                    json={
                        "success": True,
                        "data": [{"id": "sup-1", "supplierName": "Sharma Traders", "active": True}],
                    },
                )
            return httpx.Response(
                200,
                json={
                    "success": True,
                    "data": [{"id": "prod-1", "productName": "OPC Cement", "active": True}],
                },
            )

        app.dependency_overrides[get_backend_client] = lambda: BackendClient(
            base_url="http://backend:8080",
            transport=httpx.MockTransport(handler),
        )

        client = TestClient(app)
        response = client.post(
            "/api/v1/quotations/match-entities",
            headers={"Authorization": "Bearer jwt-123"},
            json={
                "businessId": "biz-1",
                "quotation": {
                    "supplierName": "sharma traders",
                    "items": [{"productName": "OPC Cement", "quantity": "50", "unit": "BAG", "unitPrice": "340"}],
                    "warnings": [],
                },
            },
        )

        self.assertEqual(response.status_code, 200)
        body = response.json()
        self.assertEqual(body["supplierMatch"]["status"], MatchStatus.MATCHED.value)
        self.assertEqual(body["supplierMatch"]["matchedId"], "sup-1")
        self.assertFalse(body["requiresManualSelection"])
        self.assertEqual(body["items"][0]["productMatch"]["matchedId"], "prod-1")

    def test_ambiguous_matches_require_manual_selection_and_do_not_auto_pick(self) -> None:
        def handler(request: httpx.Request) -> httpx.Response:
            if request.url.path == "/api/suppliers":
                return httpx.Response(
                    200,
                    json={
                        "success": True,
                        "data": [
                            {"id": "sup-1", "supplierName": "Sharma Traders North", "active": True},
                            {"id": "sup-2", "supplierName": "Sharma Traders South", "active": True},
                        ],
                    },
                )
            return httpx.Response(200, json={"success": True, "data": []})

        app.dependency_overrides[get_backend_client] = lambda: BackendClient(
            base_url="http://backend:8080",
            transport=httpx.MockTransport(handler),
        )

        client = TestClient(app)
        response = client.post(
            "/api/v1/quotations/match-entities",
            headers={"Authorization": "Bearer jwt-123"},
            json={
                "businessId": "biz-1",
                "quotation": {
                    "supplierName": "Sharma Traders",
                    "items": [{"productName": "Unknown Item", "quantity": "10", "unit": "BAG", "unitPrice": "100"}],
                    "warnings": [],
                },
            },
        )

        self.assertEqual(response.status_code, 200)
        body = response.json()
        self.assertEqual(body["supplierMatch"]["status"], MatchStatus.AMBIGUOUS.value)
        self.assertIsNone(body["supplierMatch"]["matchedId"])
        self.assertTrue(body["supplierMatch"]["requiresManualSelection"])
        self.assertEqual(len(body["supplierMatch"]["candidates"]), 2)
        self.assertEqual(body["items"][0]["productMatch"]["status"], MatchStatus.UNMATCHED.value)
        self.assertTrue(body["requiresManualSelection"])

    def test_rejects_missing_authorization_header(self) -> None:
        client = TestClient(app)
        response = client.post(
            "/api/v1/quotations/match-entities",
            json={
                "businessId": "biz-1",
                "quotation": {"supplierName": "Sharma Traders", "items": [], "warnings": []},
            },
        )
        self.assertEqual(response.status_code, 401)
