# BolSauda AI Service

Python 3.11+ FastAPI service for voice transcription, AI-assisted quotation extraction, and entity matching. It never accesses PostgreSQL directly; all business data and financial calculations are owned by the Spring Boot backend.

## Prerequisites

- Python 3.11+

## Setup

1. Navigate to the `ai-service` directory:
   ```powershell
   cd ai-service
   ```

2. Create and activate a virtual environment:
   ```powershell
   python -m venv .venv
   .\.venv\Scripts\Activate.ps1
   ```
   On macOS/Linux:
   ```bash
   python3 -m venv .venv
   source .venv/bin/activate
   ```

3. Install dependencies:
   ```powershell
   pip install -r requirements.txt
   ```

4. Configure environment variables:
   ```powershell
   Copy-Item .env.example .env
   ```

## Environment Variables

| Variable | Description | Default |
|---|---|---|
| `APP_NAME` | FastAPI application title | `BolSauda AI Service` |
| `SERVICE_NAME` | Service identifier returned by `/health` | `ai-service` |
| `APP_VERSION` | Service version | `0.1.0` |
| `APP_ENV` | Environment name (`development`, `production`) | `development` |
| `HOST` | Bind host | `0.0.0.0` |
| `PORT` | Bind port | `8000` |
| `AI_PROVIDER` | Text AI provider (`gemini`) | `gemini` |
| `SPEECH_PROVIDER` | Speech-to-text provider (`gemini`) | `gemini` |
| `GEMINI_API_KEY` | Gemini API key (keep out of source code) | *(empty)* |
| `GEMINI_MODEL` | Gemini model name | `gemini-2.5-flash` |
| `AI_REQUEST_TIMEOUT_SECONDS` | Timeout for AI/speech calls | `20.0` |
| `MAX_AUDIO_FILE_SIZE_MB` | Maximum uploaded audio size in MB | `10` |
| `BACKEND_BASE_URL` | Spring Boot backend base URL | `http://localhost:8080` |
| `BACKEND_TIMEOUT_SECONDS` | Timeout for Spring Boot calls | `10.0` |

## Run & Test

Start the server:
```powershell
uvicorn app.main:app --host 0.0.0.0 --port 8000 --reload
```

Run the automated unit test suite (uses mocked AI/speech/backend responses):
```powershell
python -m unittest discover -s tests -v
```

## API Examples

### 1. Health Check
`GET /health`
```json
{
  "status": "UP",
  "service": "ai-service",
  "version": "0.1.0",
  "environment": "development"
}
```

### 2. Extract Quotation from Text
`POST /api/v1/quotations/extract-text`
```json
{
  "quotationText": "Sharma Traders: 50 bags Cement at Rs 340 per bag, transport 500, delivery tomorrow"
}
```

### 3. Transcribe Voice
`POST /api/v1/voice/transcribe` (`multipart/form-data` with `file` and optional `language_hint`)

Supports `.mp3`, `.wav`, `.m4a`, `.webm`, `.ogg`, `.flac` (English, Hindi, Odia).

### 4. Extract Quotation from Voice
`POST /api/v1/quotations/extract-voice` (`multipart/form-data` with `file` and optional `language_hint`)

Transcribes audio and returns `transcription`, extracted `quotation` (preserving unknowns as `null`), and `warnings` without saving.

### 5. Match Entities Against Spring Boot
`POST /api/v1/quotations/match-entities` (requires `Authorization: Bearer <jwt>`)
```json
{
  "businessId": "<business-uuid>",
  "quotation": {
    "supplierName": "Sharma Traders",
    "items": [{ "productName": "OPC Cement", "quantity": "50", "unit": "BAG", "unitPrice": "340.00" }],
    "warnings": []
  }
}
```

### 6. Confirm and Submit Quotation to Spring Boot
`POST /api/v1/quotations/confirm-submit` (requires `Authorization: Bearer <jwt>` and `"confirmed": true`)
```json
{
  "confirmed": true,
  "businessId": "<business-uuid>",
  "supplierId": "<supplier-uuid>",
  "quotationDate": "2026-11-30",
  "transportCharge": "500.00",
  "otherCharges": null,
  "items": [
    { "productId": "<product-uuid>", "quantity": "50", "unit": "BAG", "unitPrice": "340.00" }
  ]
}
```
