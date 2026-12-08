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
PostgreSQL 16 + Flyway Migrations (V1–V5)
```

---

## Core Capabilities

- **Role-Based Access Control (Backend-Enforced)**:
  - `STUDENT`: Report issues, view personal tickets and audit history, confirm resolution or reopen closed tickets, ask the grounded campus assistant.
  - `STAFF`: View and manage tickets routed to their assigned department, transition workflow statuses, log technician notes, view department SLA analytics and AI operational briefings.
  - `ADMIN`: Platform-wide analytics, recurring pattern detection, user role & department management, announcement publishing, category & department governance.
- **Authentication, Email Verification, Password Recovery & Multi-Provider Notifications**:
  - BCrypt password hashing, stateless JWT access tokens with logout revocation and session-version invalidation on password reset, plus sliding-window rate limiting on auth endpoints.
  - Supports all valid email providers (Gmail, Outlook, Hotmail, Yahoo, university addresses, and custom domains) with RFC format validation and zero domain restrictions.
  - Expiring single-use SHA-256 hashed email verification links (`email_verification_tokens`); accounts start unverified until email ownership is confirmed and surface clear feedback if SMTP delivery fails.
  - Self-service Forgot Password & Reset Password flow using single-use SHA-256 hashed tokens (`password_reset_tokens`) with 30-minute expiration and anti-enumeration responses.
  - Configured SMTP (`JavaMailSender`) dispatch for welcome + verification emails on registration, verification resends, and password-reset links.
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
- `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`, `MAIL_FROM_NAME`, `EMAIL_VERIFICATION_EXPIRATION_HOURS`: CampusPulse configured SMTP sender settings for external email delivery and verification link expiration
- `FRONTEND_BASE_URL` & `CORS_ALLOWED_ORIGINS`: Frontend URL used in email reset links (`https://aayushbodh726-sketch.github.io/campuspulse-ai` for GitHub Pages) and allowed CORS origins (`https://aayushbodh726-sketch.github.io`)
- `VITE_API_BASE_URL` & `VITE_APP_BASE_PATH`: Frontend build variables (for GitHub Pages, set `VITE_API_BASE_URL` to your deployed Spring Boot URL and `VITE_APP_BASE_PATH=/campuspulse-ai/`)
- `APP_DEMO_SEED` & `APP_DEMO_DEFAULT_PASSWORD`: Optional local demo data seeding (`false` in `prod`)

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

## GitHub Pages Deployment

When deploying the frontend to GitHub Pages (`https://aayushbodh726-sketch.github.io/campuspulse-ai/`):

1. Deploy the Spring Boot backend separately (e.g., Render, Railway, Fly.io, or Cloud Run) with `CORS_ALLOWED_ORIGINS=https://aayushbodh726-sketch.github.io` and `FRONTEND_BASE_URL=https://aayushbodh726-sketch.github.io/campuspulse-ai`.
2. Build the frontend with:
   ```bash
   VITE_APP_BASE_PATH=/campuspulse-ai/ VITE_API_BASE_URL=https://your-backend-origin.example.com npm run build
   ```
3. Publish `dist/` to GitHub Pages (ensure `dist/404.html` is included for deep-link SPA routing such as `/reset-password?token=...`).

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
