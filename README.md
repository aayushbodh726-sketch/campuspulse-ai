# CampusPulse AI

A full-stack university issue-reporting, operational workflow, and campus intelligence platform built with **React 19 + TypeScript + Vite**, **Java 21 + Spring Boot 3**, **PostgreSQL + Flyway**, and **server-side Google Gemini AI**.

---

## Architecture Overview

```text
React 19 + TypeScript + Tailwind CSS (Port 3000)
               │
               │ HTTP / JSON (/api/*)
               ▼
Spring Boot 3.4 REST API (Port 8080)
  ├── Spring Security (JWT + BCrypt + Role RBAC + Rate Limiting)
  ├── Spring Data JPA / Hibernate (validate mode)
  ├── Server-Side Google Gemini AI Gateway (Verified FAQ + Scoped Context)
  └── Swagger / OpenAPI (/swagger-ui.html)
               │
               ▼
PostgreSQL 16 + Flyway Migrations (V1–V3)
```

---

## Core Capabilities

- **Role-Based Access Control (Backend-Enforced)**:
  - `STUDENT`: Report issues, view personal tickets and audit history, confirm resolution or reopen closed tickets, ask the grounded campus assistant.
  - `STAFF`: View and manage tickets routed to their assigned department, transition workflow statuses, log technician notes, view department SLA analytics and AI operational briefings.
  - `ADMIN`: Platform-wide analytics, recurring pattern detection, user role & department management, announcement publishing, category & department governance.
- **Deterministic Routing & SLA Policy**: Category-based routing automatically assigns the responsible department, calculates priority (`LOW`, `MEDIUM`, `HIGH`, `CRITICAL`) and resolution deadlines (4h–120h), and logs immutable `ticket_history` audit entries on every change.
- **Server-Side Gemini AI Integration**: `GEMINI_API_KEY` stays strictly on the Spring Boot backend. Prompts are grounded in verified `campus_faqs` and strictly scoped to the requesting user's authorized tickets and analytics.
- **Real Database Analytics**: Live totals, open/resolved/overdue counts, true average resolution times (`null` when 0 resolved tickets instead of fabricated numbers), department SLA metrics, and 90-day recurring location issue detection.

---

## Environment Setup

Copy `.env.example` to `.env` and set strong local/production secrets (never commit `.env`):

```bash
cp .env.example .env
```

Key environment variables:
- `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`: PostgreSQL connection settings
- `JWT_SECRET`: Base64 256-bit+ signing key for JWT tokens
- `GEMINI_API_KEY` & `GEMINI_MODEL` (default `gemini-4-hydrogen`): Server-side Gemini configuration
- `APP_DEMO_SEED` & `APP_DEMO_DEFAULT_PASSWORD`: Optional local demo data seeding (`false` in `prod`)
- `CORS_ALLOWED_ORIGINS`: Allowed frontend origins

---

## Running Locally (Development)

### 1. Start PostgreSQL
Ensure PostgreSQL is running locally with database `campuspulse`.

### 2. Run Spring Boot Backend
```bash
cd backend
mvn spring-boot:run
```
- API runs at `http://localhost:8080`
- Swagger UI (dev): `http://localhost:8080/swagger-ui.html`
- Health endpoint: `http://localhost:8080/actuator/health`

### 3. Run React Frontend
```bash
npm install
npm run dev
```
Open **http://localhost:3000** in your browser. Vite automatically proxies `/api/*` requests to `http://localhost:8080`.

---

## Docker Compose Deployment (Production Profile)

```bash
# 1. Configure .env with production DB_PASSWORD, JWT_SECRET, and GEMINI_API_KEY
cp .env.example .env

# 2. Build and start PostgreSQL + Spring Boot (prod profile) + Nginx React frontend
docker compose up --build -d

# 3. Check container health
docker compose ps
```

- Frontend & reverse proxy: `http://localhost:3000` (configurable via `FRONTEND_PORT`)
- Backend healthcheck: `http://localhost:8080/actuator/health`

---

## Automated Testing

### Frontend Tests (Vitest + Testing Library)
```bash
npm test
npm run lint
npm run build
```

### Backend Tests (JUnit 5 + Spring Boot Test + MockMvc)
```bash
cd backend
mvn test
```

---

## License
MIT
