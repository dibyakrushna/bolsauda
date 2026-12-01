import json
import unittest

from fastapi.testclient import TestClient

from app.main import app
from app.schemas.voice import VoiceTranscriptionResponse
from app.services.ai_factory import get_ai_provider
from app.services.ai_provider import AIProvider, AIProviderError
from app.services.speech_factory import get_speech_provider
from app.services.speech_provider import SpeechProvider


class StubAIProvider(AIProvider):
    def __init__(self, response_text: str | None = None, error: AIProviderError | None = None) -> None:
        self._response_text = response_text or ""
        self._error = error

    async def generate_text(self, prompt: str, system_instruction: str | None = None) -> str:
        if self._error is not None:
            raise self._error
        return self._response_text


class QuotationExtractionEndpointTests(unittest.TestCase):
    def tearDown(self) -> None:
        app.dependency_overrides.clear()

    def test_extracts_multi_item_quotation_with_unknown_charges_as_null(self) -> None:
        ai_json = json.dumps(
            {
                "supplierName": "Sharma Traders",
                "quotationNumber": None,
                "quotationDate": "2026-11-30",
                "expectedDeliveryDate": "2026-12-01",
                "transportCharge": None,
                "otherCharges": None,
                "discountAmount": None,
                "notes": "Tomorrow delivery",
                "items": [
                    {
                        "productName": "Cement",
                        "quantity": "50",
                        "unit": "BAG",
                        "unitPrice": "340.00",
                    },
                    {
                        "productName": "TMT Bar 12mm",
                        "quantity": "100",
                        "unit": "KG",
                        "unitPrice": "68.50",
                    },
                ],
                "warnings": ["Transport charge was not specified and left unknown."],
            }
        )
        app.dependency_overrides[get_ai_provider] = lambda: StubAIProvider(response_text=ai_json)

        client = TestClient(app)
        response = client.post(
            "/api/v1/quotations/extract-text",
            json={"quotationText": "Sharma Traders: 50 bags cement at 340, 100 kg TMT at 68.50, delivery tomorrow"},
        )

        self.assertEqual(response.status_code, 200)
        body = response.json()
        self.assertEqual(body["supplierName"], "Sharma Traders")
        self.assertIsNone(body["transportCharge"])
        self.assertIsNone(body["otherCharges"])
        self.assertEqual(len(body["items"]), 2)
        self.assertEqual(len(body["warnings"]), 1)

    def test_strips_markdown_fences_from_ai_response(self) -> None:
        wrapped = '```json\n{"supplierName": "Patel Hardware", "items": [], "warnings": []}\n```'
        app.dependency_overrides[get_ai_provider] = lambda: StubAIProvider(response_text=wrapped)

        client = TestClient(app)
        response = client.post(
            "/api/v1/quotations/extract-text",
            json={"quotationText": "Patel Hardware quote"},
        )

        self.assertEqual(response.status_code, 200)
        self.assertEqual(response.json()["supplierName"], "Patel Hardware")

    def test_rejects_invalid_ai_payload_with_502(self) -> None:
        invalid_ai_json = json.dumps(
            {
                "supplierName": "Sharma Traders",
                "items": [{"productName": "Cement", "quantity": "-5", "unit": "BAG", "unitPrice": "340"}],
                "warnings": [],
            }
        )
        app.dependency_overrides[get_ai_provider] = lambda: StubAIProvider(response_text=invalid_ai_json)

        client = TestClient(app)
        response = client.post(
            "/api/v1/quotations/extract-text",
            json={"quotationText": "Sharma Traders 5 bags cement"},
        )

        self.assertEqual(response.status_code, 502)

    def test_rejects_blank_quotation_text(self) -> None:
        client = TestClient(app)
        response = client.post(
            "/api/v1/quotations/extract-text",
            json={"quotationText": "   "},
        )
        self.assertEqual(response.status_code, 422)

    def test_propagates_provider_timeout_as_504(self) -> None:
        app.dependency_overrides[get_ai_provider] = lambda: StubAIProvider(
            error=AIProviderError("AI provider request timed out.", status_code=504)
        )

        client = TestClient(app)
        response = client.post(
            "/api/v1/quotations/extract-text",
            json={"quotationText": "Sharma Traders 50 bags cement"},
        )

        self.assertEqual(response.status_code, 504)
        self.assertEqual(response.json()["detail"], "AI provider request timed out.")


class _StubSpeechProvider(SpeechProvider):
    def __init__(
        self,
        result: VoiceTranscriptionResponse | None = None,
        error: AIProviderError | None = None,
    ) -> None:
        self._result = result
        self._error = error

    async def transcribe(
        self,
        audio_bytes: bytes,
        mime_type: str,
        language_hint: str | None = None,
    ) -> VoiceTranscriptionResponse:
        if self._error is not None:
            raise self._error
        assert self._result is not None
        return self._result


class VoiceQuotationExtractionWorkflowTests(unittest.TestCase):
    def tearDown(self) -> None:
        app.dependency_overrides.clear()

    def test_extracts_voice_to_multi_item_quotation(self) -> None:
        app.dependency_overrides[get_speech_provider] = lambda: _StubSpeechProvider(
            VoiceTranscriptionResponse(
                text="Sharma Traders 50 bag cement at 340 and 100 kg TMT at 68.50",
                detectedLanguage="en",
                provider="gemini",
            )
        )
        ai_json = json.dumps(
            {
                "supplierName": "Sharma Traders",
                "quotationDate": "2026-11-30",
                "transportCharge": None,
                "otherCharges": None,
                "discountAmount": None,
                "items": [
                    {"productName": "Cement", "quantity": "50", "unit": "BAG", "unitPrice": "340.00"},
                    {"productName": "TMT Bar", "quantity": "100", "unit": "KG", "unitPrice": "68.50"},
                ],
                "warnings": ["Transport charge was not mentioned."],
            }
        )
        app.dependency_overrides[get_ai_provider] = lambda: StubAIProvider(response_text=ai_json)

        client = TestClient(app)
        response = client.post(
            "/api/v1/quotations/extract-voice",
            files={"file": ("quote.wav", b"RIFF....WAVEfmt ", "audio/wav")},
        )

        self.assertEqual(response.status_code, 200)
        body = response.json()
        self.assertEqual(body["transcription"]["detectedLanguage"], "en")
        self.assertEqual(body["quotation"]["supplierName"], "Sharma Traders")
        self.assertIsNone(body["quotation"]["transportCharge"])
        self.assertEqual(len(body["quotation"]["items"]), 2)
        self.assertEqual(body["warnings"], ["Transport charge was not mentioned."])

    def test_returns_error_when_transcription_fails(self) -> None:
        app.dependency_overrides[get_speech_provider] = lambda: _StubSpeechProvider(
            error=AIProviderError("Speech transcription request timed out.", status_code=504)
        )
        app.dependency_overrides[get_ai_provider] = lambda: StubAIProvider(response_text="{}")

        client = TestClient(app)
        response = client.post(
            "/api/v1/quotations/extract-voice",
            files={"file": ("quote.wav", b"RIFF....WAVEfmt ", "audio/wav")},
        )

        self.assertEqual(response.status_code, 504)
        self.assertEqual(response.json()["detail"], "Speech transcription request timed out.")

    def test_returns_error_when_extraction_fails(self) -> None:
        app.dependency_overrides[get_speech_provider] = lambda: _StubSpeechProvider(
            VoiceTranscriptionResponse(text="unclear audio", detectedLanguage="hi", provider="gemini")
        )
        app.dependency_overrides[get_ai_provider] = lambda: StubAIProvider(response_text="not-json")

        client = TestClient(app)
        response = client.post(
            "/api/v1/quotations/extract-voice",
            files={"file": ("quote.wav", b"RIFF....WAVEfmt ", "audio/wav")},
        )

        self.assertEqual(response.status_code, 502)

    def test_rejects_empty_audio(self) -> None:
        client = TestClient(app)
        response = client.post(
            "/api/v1/quotations/extract-voice",
            files={"file": ("empty.wav", b"", "audio/wav")},
        )
        self.assertEqual(response.status_code, 400)

    def test_extracts_hinglish_quotation_with_separate_loading_unloading_gst_and_phone_fallback(
        self,
    ) -> None:
        hinglish_text = (
            "Mujhe Ramesh Traders ka quotation mila hai. Enterprise Ramesh Building Material hai. "
            "Contact person Ramesh Kumar, mobile nau aath saat chhe paanch char teen do ek shunya. "
            "Quotation number RT-2026105, quotation date 1 December 2026, delivery 5 December 2026. "
            "UltraTech Cement 100 bag, category Cement, brand UltraTech, OPC 53 Grade, 380 rupaiye per bag. "
            "TMT Steel 12mm 2 ton, Tata Tiscon, Fe 500D, 58000 per ton. "
            "River Sand 500 cubic feet, First Quality, 55 per cubic feet. "
            "Transport 2500, loading 500, unloading 300, discount 1000, GST 18 percent. "
            "Payment full payment after delivery, validity 7 days."
        )
        # Stub omits supplierPhone to verify spoken-digit fallback recovery
        ai_json = json.dumps(
            {
                "supplierName": "Ramesh Traders",
                "proprietorName": "Ramesh Kumar",
                "enterpriseName": "Ramesh Building Material",
                "supplierPhone": None,
                "quotationNumber": "RT-2026105",
                "quotationDate": "2026-12-01",
                "expectedDeliveryDate": "2026-12-05",
                "transportCharge": "2500",
                "loadingCharge": "500",
                "unloadingCharge": "300",
                "otherCharges": None,
                "discountAmount": "1000",
                "gstPercent": "18%",
                "taxAmount": None,
                "paymentTerms": "Full payment after delivery",
                "validityDays": 7,
                "validityText": "7 days",
                "items": [
                    {
                        "productName": "UltraTech Cement",
                        "category": "Cement",
                        "brand": "UltraTech",
                        "qualitySpecification": "OPC 53 Grade",
                        "quantity": 100,
                        "unit": "BAG",
                        "unitPrice": 380,
                    },
                    {
                        "productName": "TMT Steel 12mm",
                        "category": "Steel",
                        "brand": "Tata Tiscon",
                        "qualitySpecification": "Fe 500D",
                        "quantity": 2,
                        "unit": "TON",
                        "unitPrice": 58000,
                    },
                    {
                        "productName": "River Sand",
                        "category": "Sand",
                        "brand": None,
                        "qualitySpecification": "First Quality",
                        "quantity": 500,
                        "unit": "CUBIC_FEET",
                        "unitPrice": 55,
                    },
                ],
                "warnings": ["River Sand brand not mentioned and left null."],
            }
        )
        app.dependency_overrides[get_ai_provider] = lambda: StubAIProvider(response_text=ai_json)

        client = TestClient(app)
        response = client.post(
            "/api/v1/quotations/extract-text",
            json={"quotationText": hinglish_text},
        )

        self.assertEqual(response.status_code, 200)
        body = response.json()
        self.assertEqual(body["supplierName"], "Ramesh Traders")
        self.assertEqual(body["proprietorName"], "Ramesh Kumar")
        self.assertEqual(body["enterpriseName"], "Ramesh Building Material")
        self.assertEqual(body["supplierPhone"], "9876543210")
        self.assertEqual(body["quotationNumber"], "RT-2026105")
        self.assertEqual(body["quotationDate"], "2026-12-01")
        self.assertEqual(body["expectedDeliveryDate"], "2026-12-05")
        self.assertEqual(body["loadingCharge"], "500")
        self.assertEqual(body["unloadingCharge"], "300")
        self.assertIsNone(body["otherCharges"])
        self.assertEqual(body["gstPercent"], "18")
        self.assertIsNone(body["taxAmount"])
        self.assertEqual(body["paymentTerms"], "Full payment after delivery")
        self.assertEqual(body["validityText"], "7 days")
        self.assertEqual(body["items"][0]["brand"], "UltraTech")
        self.assertEqual(body["items"][0]["qualitySpecification"], "OPC 53 Grade")
        self.assertIsNone(body["items"][2]["brand"])
