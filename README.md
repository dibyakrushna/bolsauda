# BolSauda

BolSauda is a voice-first supplier quotation and purchase intelligence application for small hardware and construction-material businesses in India.

## Technology Stack

- **Frontend:** React + TypeScript (`frontend/`)
- **Backend:** Java 21 + Spring Boot 3 + Spring Data JPA (`backend/`)
- **AI Service:** Python 3.11+ + FastAPI (`ai-service/`)
- **Database:** PostgreSQL 16
- **API Communication:** REST

## Directory Structure

```text
bolsauda/
├── frontend/            # React + TypeScript web application
├── backend/             # Java 21 + Spring Boot 3 backend service
├── ai-service/          # Python 3.11+ + FastAPI AI and voice processing service
├── docs/                # Project documentation
├── .env.example         # Example environment variables
├── docker-compose.yml   # Full-stack local orchestration (PostgreSQL + 3 services)
├── .gitignore
├── AGENTS.md            # Permanent development instructions for AI coding agents
└── README.md            # Project overview and setup instructions
```

## Health-Check Endpoints

| Service | Endpoint | Default URL (Docker) | Default URL (Local Dev) | Purpose |
| --- | --- | --- | --- | --- |
| Frontend | `GET /health` | `http://localhost:3000/health` | — | Nginx static health check |
| Backend (Aggregated) | `GET /api/health` | `http://localhost:8080/api/health` | `http://localhost:8080/api/health` | Verifies Backend, PostgreSQL, and AI Service |
| Backend (Actuator) | `GET /actuator/health/readiness` | `http://localhost:8080/actuator/health/readiness` | `http://localhost:8080/actuator/health/readiness` | Spring Boot readiness probe |
| AI Service | `GET /health` | `http://localhost:8000/health` | `http://localhost:8000/health` | FastAPI liveness check |

## Quick Start with Docker Compose

1. Copy the example environment file:

   ```powershell
   Copy-Item .env.example .env
   ```

2. Build and start PostgreSQL, `ai-service`, `backend`, and `frontend`:

   ```powershell
   docker compose up --build
   ```

3. Verify the services:
   - Open `http://localhost:3000` in a browser to see the live System Health panel.
   - Or query the aggregated backend health endpoint:

     ```powershell
     curl http://localhost:8080/api/health
     ```

   Expected response when all services are healthy:

   ```json
   {
     "status": "UP",
     "service": "backend",
     "timestamp": "...",
     "dependencies": {
       "database": { "status": "UP", "detail": "PostgreSQL reachable" },
       "aiService": { "status": "UP", "detail": "FastAPI ai-service reachable" }
     }
   }
   ```

## Local Development (Without Docker for App Services)

### 1. Start PostgreSQL

```powershell
docker compose up -d postgres
```

### 2. Start AI Service (FastAPI)

```powershell
cd ai-service
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
uvicorn app.main:app --reload --port 8000
```

### 3. Start Backend (Spring Boot)

Requires Java 21 and Maven 3.9+:

```powershell
cd backend
mvn spring-boot:run
```

### 4. Start Frontend (React + Vite)

Requires Node.js 20+:

```powershell
cd frontend
npm install
npm run dev
```

The Vite dev server runs on `http://localhost:5173` and proxies `/api/*` requests to `http://localhost:8080`.
