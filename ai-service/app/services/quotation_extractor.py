import json
import re
from datetime import date

from pydantic import ValidationError

from app.schemas.quotation import ExtractedQuotationResponse, ProductUnit
from app.services.ai_provider import AIProvider, AIProviderError

SYSTEM_INSTRUCTION = (
    "You are a strict data-extraction assistant for BolSauda, a hardware and "
    "construction-material purchasing app in India. Understand English, Hindi, Odia, "
    "and Hinglish (Romanized Hindi mixed with English). "
    "Extract supplier quotation details from the provided text and return ONLY valid JSON "
    "matching the exact schema.\n"
    "Strict rules:\n"
    "1. Never invent supplier names, phone numbers, brands, product names, quantities, "
    "units, prices, charges, percentages, or dates. Use null for any unstated value.\n"
    "2. Never treat unknown charges as 0.\n"
    "3. Keep supplierName (e.g. 'Ramesh Traders'), proprietorName (owner/contact person, "
    "e.g. 'Ramesh Kumar'), and enterpriseName (company/firm name, e.g. 'Ramesh Building Material') "
    "in separate fields. Do not replace supplierName with enterpriseName when both are given.\n"
    "4. Extract Indian mobile/phone numbers even when spaced, hyphenated, prefixed with +91/0, "
    "or spoken digit-by-digit into supplierPhone as clean 10 digits.\n"
    "5. Keep each product's productName (e.g. 'UltraTech Cement', 'TMT Steel 12mm', 'River Sand'), "
    "category (e.g. 'Cement', 'Steel', 'Sand', 'Bricks'), brand (e.g. 'UltraTech', 'Tata Tiscon'), "
    "and qualitySpecification (e.g. 'OPC 53 Grade', 'Fe 500D', 'First Quality') in SEPARATE fields. "
    "NEVER merge grade, quality, or specifications into productName.\n"
    "6. Keep transportCharge, loadingCharge, unloadingCharge, and otherCharges separate. "
    "Do not merge loadingCharge and unloadingCharge into one field or into otherCharges.\n"
    "7. Extract GST/tax percentages into gstPercent as a number from 0 to 100 "
    "(for example: '18%' or '18 percent' MUST be 18, NEVER 1800 or 0.18). "
    "Leave taxAmount null unless an explicit rupee tax total is stated.\n"
    "8. Add a clear warning in 'warnings' whenever any field is missing, brand is uncertain, "
    "or transcription phrasing is ambiguous."
)

_SPOKEN_DIGIT_WORDS = {
    "zero": "0",
    "oh": "0",
    "shunya": "0",
    "one": "1",
    "ek": "1",
    "two": "2",
    "do": "2",
    "three": "3",
    "teen": "3",
    "four": "4",
    "char": "4",
    "chaar": "4",
    "five": "5",
    "paanch": "5",
    "panch": "5",
    "six": "6",
    "chhe": "6",
    "che": "6",
    "seven": "7",
    "saat": "7",
    "sat": "7",
    "eight": "8",
    "aath": "8",
    "ath": "8",
    "nine": "9",
    "nau": "9",
    "no": "9",
}


def extract_indian_phone_from_text(text: str) -> str | None:
    """Finds an explicit 10-digit Indian phone number (including spaced/spoken digits) if present."""
    if not text:
        return None

    # Direct digit sequences (allow spaces or hyphens between digits, optional +91/0)
    digit_matches = re.finditer(
        r"(?:\+?91[\s-]*)?(?:\(?0\)?[\s-]*)?([6-9](?:[\s-]*\d){9})(?!\d)",
        text,
    )
    for match in digit_matches:
        digits = re.sub(r"\D", "", match.group(1))
        if len(digits) == 10:
            return digits

    # Word-by-word spoken phone fallback (e.g. "nine eight seven six five four three two one zero")
    tokens = re.findall(r"[a-zA-Z0-9]+", text.lower())
    mapped = [_SPOKEN_DIGIT_WORDS.get(tok, tok if tok.isdigit() and len(tok) == 1 else None) for tok in tokens]
    run: list[str] = []
    for item in mapped:
        if item is not None:
            run.append(item)
            if len(run) == 12 and run[:2] == ["9", "1"]:
                run = run[2:]
            if len(run) == 10 and run[0] in {"6", "7", "8", "9"}:
                return "".join(run)
        else:
            run.clear()

    return None


class QuotationExtractor:
    def __init__(self, ai_provider: AIProvider) -> None:
        self._ai_provider = ai_provider

    async def extract_from_text(
        self,
        quotation_text: str,
        reference_date: date | None = None,
    ) -> ExtractedQuotationResponse:
        today_str = (reference_date or date.today()).isoformat()
        allowed_units = ", ".join(unit.value for unit in ProductUnit)

        prompt = (
            f"Reference date (today): {today_str}\n"
            f"Allowed unit enum values: {allowed_units}\n\n"
            "Return ONLY a JSON object with these keys:\n"
            "{\n"
            '  "supplierName": string | null,\n'
            '  "proprietorName": string | null,\n'
            '  "enterpriseName": string | null,\n'
            '  "supplierPhone": string | null,\n'
            '  "quotationNumber": string | null,\n'
            '  "quotationDate": "YYYY-MM-DD" | null,\n'
            '  "expectedDeliveryDate": "YYYY-MM-DD" | null,\n'
            '  "transportCharge": string_or_number | null,\n'
            '  "loadingCharge": string_or_number | null,\n'
            '  "unloadingCharge": string_or_number | null,\n'
            '  "otherCharges": string_or_number | null,\n'
            '  "discountAmount": string_or_number | null,\n'
            '  "gstPercent": number | null,\n'
            '  "taxAmount": string_or_number | null,\n'
            '  "paymentTerms": string | null,\n'
            '  "validityDays": integer | null,\n'
            '  "validityText": string | null,\n'
            '  "notes": string | null,\n'
            '  "items": [\n'
            '    {\n'
            '      "productName": string,\n'
            '      "category": string | null,\n'
            '      "brand": string | null,\n'
            '      "qualitySpecification": string | null,\n'
            '      "quantity": string_or_number | null,\n'
            '      "unit": string | null,\n'
            '      "unitPrice": string_or_number | null\n'
            "    }\n"
            "  ],\n"
            '  "warnings": [string]\n'
            "}\n\n"
            "Extraction reminders:\n"
            "- Keep supplierName, proprietorName, and enterpriseName distinct.\n"
            "- Normalize spaced or digit-by-digit Indian phone numbers into 10 digits in supplierPhone.\n"
            "- Keep productName concise without merging qualitySpecification inside it.\n"
            "- Keep loadingCharge and unloadingCharge separate.\n"
            "- Express 18% GST as gstPercent: 18 (never 1800 or 0.18).\n"
            "- Set unknown fields to null, and note uncertain brands/ambiguities in warnings.\n\n"
            f"Quotation text:\n{quotation_text}"
        )

        raw_response = await self._ai_provider.generate_text(
            prompt=prompt,
            system_instruction=SYSTEM_INSTRUCTION,
        )
        return self._parse_and_validate(raw_response, source_text=quotation_text)

    def _parse_and_validate(
        self,
        raw_response: str,
        source_text: str = "",
    ) -> ExtractedQuotationResponse:
        cleaned = self._strip_markdown_fences(raw_response)
        try:
            payload = json.loads(cleaned)
        except ValueError as exc:
            raise AIProviderError(
                "AI response was not valid JSON.",
                status_code=502,
            ) from exc

        if isinstance(payload, dict):
            if not payload.get("supplierPhone") and source_text:
                fallback_phone = extract_indian_phone_from_text(source_text)
                if fallback_phone:
                    payload["supplierPhone"] = fallback_phone

        try:
            return ExtractedQuotationResponse.model_validate(payload)
        except ValidationError as exc:
            raise AIProviderError(
                "AI response failed quotation schema validation.",
                status_code=502,
            ) from exc

    @staticmethod
    def _strip_markdown_fences(text: str) -> str:
        stripped = text.strip()
        if stripped.startswith("```"):
            lines = stripped.splitlines()
            if len(lines) >= 2 and lines[0].startswith("```"):
                lines = lines[1:]
            if lines and lines[-1].strip() == "```":
                lines = lines[:-1]
            return "\n".join(lines).strip()
        return stripped
