import unittest
from decimal import Decimal

from pydantic import ValidationError

from app.schemas.quotation import ExtractedQuotationResponse, ProductUnit


class QuotationSchemaTests(unittest.TestCase):
    def test_valid_complete_extraction_payload(self) -> None:
        payload = {
            "supplierName": "Sharma Traders",
            "quotationNumber": "QT-2026-014",
            "quotationDate": "2026-11-30",
            "expectedDeliveryDate": "2026-12-01",
            "transportCharge": "500.00",
            "otherCharges": "0.00",
            "discountAmount": None,
            "notes": "Unloading included",
            "items": [
                {
                    "productName": "OPC Cement",
                    "quantity": "50",
                    "unit": "BAG",
                    "unitPrice": "340.00",
                },
                {
                    "productName": "River Sand",
                    "quantity": "2",
                    "unit": "LOAD",
                    "unitPrice": "4500.00",
                },
            ],
            "warnings": [],
        }

        parsed = ExtractedQuotationResponse.model_validate(payload)
        self.assertEqual(parsed.supplierName, "Sharma Traders")
        self.assertEqual(parsed.transportCharge, Decimal("500.00"))
        self.assertIsNone(parsed.discountAmount)
        self.assertEqual(len(parsed.items), 2)
        self.assertEqual(parsed.items[0].unit, ProductUnit.BAG)

    def test_unknown_charges_remain_none_not_zero(self) -> None:
        payload = {
            "supplierName": "Patel Hardware",
            "quotationDate": "2026-11-30",
            "items": [
                {
                    "productName": "TMT Bar 12mm",
                    "quantity": "100",
                    "unit": "KG",
                    "unitPrice": "68.50",
                }
            ],
            "warnings": ["Transport charge was not mentioned and left unknown."],
        }

        parsed = ExtractedQuotationResponse.model_validate(payload)
        self.assertIsNone(parsed.transportCharge)
        self.assertIsNone(parsed.otherCharges)
        self.assertIsNone(parsed.discountAmount)
        self.assertEqual(len(parsed.warnings), 1)

    def test_rejects_negative_price_and_zero_quantity(self) -> None:
        invalid_payload = {
            "supplierName": "Sharma Traders",
            "items": [
                {
                    "productName": "Cement",
                    "quantity": "0",
                    "unit": "BAG",
                    "unitPrice": "-10.00",
                }
            ],
        }
        with self.assertRaises(ValidationError):
            ExtractedQuotationResponse.model_validate(invalid_payload)

    def test_validates_extended_fields_phones_and_gst_percent_normalization(self) -> None:
        payload = {
            "supplierName": "Ramesh Traders",
            "proprietorName": "Ramesh Kumar",
            "enterpriseName": "Ramesh Building Material",
            "supplierPhone": "+91 98765-43210",
            "quotationNumber": "RT-2026105",
            "quotationDate": "2026-12-01",
            "expectedDeliveryDate": "2026-12-05",
            "transportCharge": "2500",
            "loadingCharge": "500",
            "unloadingCharge": "300",
            "discountAmount": "1000",
            "gstPercent": "18%",
            "paymentTerms": "Full payment after delivery",
            "validityDays": 7,
            "validityText": "7 days",
            "items": [
                {
                    "productName": "UltraTech Cement",
                    "category": "Cement",
                    "brand": "UltraTech",
                    "qualitySpecification": "OPC 53 Grade",
                    "quantity": "100",
                    "unit": "BAG",
                    "unitPrice": "380",
                }
            ],
            "warnings": [],
        }

        parsed = ExtractedQuotationResponse.model_validate(payload)
        self.assertEqual(parsed.supplierName, "Ramesh Traders")
        self.assertEqual(parsed.proprietorName, "Ramesh Kumar")
        self.assertEqual(parsed.enterpriseName, "Ramesh Building Material")
        self.assertEqual(parsed.supplierPhone, "9876543210")
        self.assertEqual(parsed.loadingCharge, Decimal("500"))
        self.assertEqual(parsed.unloadingCharge, Decimal("300"))
        self.assertEqual(parsed.gstPercent, Decimal("18"))
        self.assertEqual(parsed.validityDays, 7)
        self.assertEqual(parsed.items[0].category, "Cement")
        self.assertEqual(parsed.items[0].brand, "UltraTech")
        self.assertEqual(parsed.items[0].qualitySpecification, "OPC 53 Grade")

        fractional = ExtractedQuotationResponse.model_validate({"gstPercent": "0.18", "items": []})
        self.assertEqual(fractional.gstPercent, Decimal("18.00"))

        with self.assertRaises(ValidationError):
            ExtractedQuotationResponse.model_validate({"gstPercent": "1800", "items": []})

    def test_rejects_delivery_date_before_quotation_date(self) -> None:
        invalid_payload = {
            "supplierName": "Sharma Traders",
            "quotationDate": "2026-11-30",
            "expectedDeliveryDate": "2026-11-28",
            "items": [],
        }
        with self.assertRaises(ValidationError):
            ExtractedQuotationResponse.model_validate(invalid_payload)

    def test_validates_extended_fields_phones_and_gst_percent_normalization(self) -> None:
        payload = {
            "supplierName": "Ramesh Traders",
            "proprietorName": "Ramesh Kumar",
            "enterpriseName": "Ramesh Building Material",
            "supplierPhone": "+91 98765-43210",
            "quotationNumber": "RT-2026105",
            "quotationDate": "2026-12-01",
            "expectedDeliveryDate": "2026-12-05",
            "transportCharge": "2500",
            "loadingCharge": "500",
            "unloadingCharge": "300",
            "discountAmount": "1000",
            "gstPercent": "18%",
            "paymentTerms": "Full payment after delivery",
            "validityDays": 7,
            "validityText": "7 days",
            "items": [
                {
                    "productName": "UltraTech Cement",
                    "category": "Cement",
                    "brand": "UltraTech",
                    "qualitySpecification": "OPC 53 Grade",
                    "quantity": "100",
                    "unit": "BAG",
                    "unitPrice": "380",
                }
            ],
            "warnings": [],
        }

        parsed = ExtractedQuotationResponse.model_validate(payload)
        self.assertEqual(parsed.supplierName, "Ramesh Traders")
        self.assertEqual(parsed.proprietorName, "Ramesh Kumar")
        self.assertEqual(parsed.enterpriseName, "Ramesh Building Material")
        self.assertEqual(parsed.supplierPhone, "9876543210")
        self.assertEqual(parsed.loadingCharge, Decimal("500"))
        self.assertEqual(parsed.unloadingCharge, Decimal("300"))
        self.assertEqual(parsed.gstPercent, Decimal("18"))
        self.assertEqual(parsed.validityDays, 7)
        self.assertEqual(parsed.items[0].category, "Cement")
        self.assertEqual(parsed.items[0].brand, "UltraTech")
        self.assertEqual(parsed.items[0].qualitySpecification, "OPC 53 Grade")

        fractional = ExtractedQuotationResponse.model_validate({"gstPercent": "0.18", "items": []})
        self.assertEqual(fractional.gstPercent, Decimal("18.00"))

        with self.assertRaises(ValidationError):
            ExtractedQuotationResponse.model_validate({"gstPercent": "1800", "items": []})

    def test_rejects_negative_transport_charge(self) -> None:
        invalid_payload = {
            "transportCharge": "-50.00",
            "items": [],
        }
        with self.assertRaises(ValidationError):
            ExtractedQuotationResponse.model_validate(invalid_payload)

    def test_validates_extended_fields_phones_and_gst_percent_normalization(self) -> None:
        payload = {
            "supplierName": "Ramesh Traders",
            "proprietorName": "Ramesh Kumar",
            "enterpriseName": "Ramesh Building Material",
            "supplierPhone": "+91 98765-43210",
            "quotationNumber": "RT-2026105",
            "quotationDate": "2026-12-01",
            "expectedDeliveryDate": "2026-12-05",
            "transportCharge": "2500",
            "loadingCharge": "500",
            "unloadingCharge": "300",
            "discountAmount": "1000",
            "gstPercent": "18%",
            "paymentTerms": "Full payment after delivery",
            "validityDays": 7,
            "validityText": "7 days",
            "items": [
                {
                    "productName": "UltraTech Cement",
                    "category": "Cement",
                    "brand": "UltraTech",
                    "qualitySpecification": "OPC 53 Grade",
                    "quantity": "100",
                    "unit": "BAG",
                    "unitPrice": "380",
                }
            ],
            "warnings": [],
        }

        parsed = ExtractedQuotationResponse.model_validate(payload)
        self.assertEqual(parsed.supplierName, "Ramesh Traders")
        self.assertEqual(parsed.proprietorName, "Ramesh Kumar")
        self.assertEqual(parsed.enterpriseName, "Ramesh Building Material")
        self.assertEqual(parsed.supplierPhone, "9876543210")
        self.assertEqual(parsed.loadingCharge, Decimal("500"))
        self.assertEqual(parsed.unloadingCharge, Decimal("300"))
        self.assertEqual(parsed.gstPercent, Decimal("18"))
        self.assertEqual(parsed.validityDays, 7)
        self.assertEqual(parsed.items[0].category, "Cement")
        self.assertEqual(parsed.items[0].brand, "UltraTech")
        self.assertEqual(parsed.items[0].qualitySpecification, "OPC 53 Grade")

        fractional = ExtractedQuotationResponse.model_validate({"gstPercent": "0.18", "items": []})
        self.assertEqual(fractional.gstPercent, Decimal("18.00"))

        with self.assertRaises(ValidationError):
            ExtractedQuotationResponse.model_validate({"gstPercent": "1800", "items": []})
