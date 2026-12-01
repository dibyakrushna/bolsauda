# Architecture Baseline

The frontend calls Spring Boot over REST. Spring Boot exclusively owns business data and connects to PostgreSQL. It calls FastAPI only for AI and voice processing. FastAPI has no database configuration, drivers, or data-access layer.

```text
Browser -> React frontend -> Spring Boot API -> PostgreSQL
                                  |
                                  +-> FastAPI AI service
```

## Service Ports & Health Checks

- **Frontend (`frontend/`)**:
  - Local dev: `http://localhost:5173` (proxies `/api/*` to `http://localhost:8080`)
  - Docker/Nginx: `http://localhost:3000` (`GET /health`, proxies `/api/*` to `http://backend:8080`)
- **Backend (`backend/`)**:
  - Port: `8080`
  - `GET /actuator/health/readiness` — Spring Boot readiness probe
  - `GET /api/health` — Aggregated health check verifying PostgreSQL (`DataSource`) and FastAPI (`GET {AI_SERVICE_URL}/health`)
- **AI Service (`ai-service/`)**:
  - Port: `8000`
  - `GET /health` — FastAPI health check
- **Database (`postgres`)**:
  - Port: `5432`

The initial baseline exposes health checks only; it deliberately contains no business-feature endpoints or persistence models.
