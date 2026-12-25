# HireIQ — AI Resume Screener & RAG Recruitment Chatbot

A recruiter-facing full-stack portal built with **Spring Boot 3**, **React + Vite**, **PostgreSQL (`pgvector` on Neon)**, and the **Google Gemini API**. Recruiters can create job descriptions, upload PDF resumes, run AI-assisted candidate screening and ranking, export CSV reports, and ask grounded questions via a RAG recruitment chatbot.

> **Live Links**
> - Frontend (Render Static Site): `https://hireiq-frontend-0rgd.onrender.com`
> - Backend (Render Web Service): `https://hireiq-backend-m1cp.onrender.com`

## Architecture

```text
React + Vite (Render Static Site)
        │  HTTPS REST (Axios, JWT Bearer)
        ▼
Spring Boot 3 Backend (Render Web Service, Docker)
  ├── Spring Security (JWT + Google OAuth2)
  ├── Apache PDFBox (in-memory PDF parsing)
  ├── Google Gemini API (screening + chat + embeddings)
  ├── PostgreSQL / Neon (JPA + pgvector HNSW cosine index)
  └── Spring Boot Actuator (/actuator/health public; /actuator/prometheus local-only)

Local-Only Monitoring Stack (Docker Compose, not deployed to Render)
  Prometheus (scrapes backend:8080/actuator/prometheus) ──► Grafana (http://localhost:3001)
```

## Features
- **Auth:** Email/password registration & login (BCrypt + JWT) and Google OAuth2.
- **Jobs:** Recruiter-scoped CRUD for job descriptions and required skills.
- **Resume Upload:** Multi-PDF drag-and-drop upload parsed in memory with Apache PDFBox (no raw PDF storage on disk).
- **AI Screening:** Structured Gemini JSON scoring (0–100), matched/missing skills, per-skill years of experience, concise explanations, rankings, Recharts visualizations, and CSV export.
- **RAG Chatbot:**
  - Semantic retrieval over `pgvector` chunks (`vector(768)`, HNSW cosine index) with strict citation validation, prompt-injection boundaries, and recruiter ownership enforcement.
  - All-candidate comparison questions (e.g., *"Who has the most Python experience?"*) bypass top-k chunk retrieval and query **all** screened candidates for the job from PostgreSQL.

## Local Setup

### Prerequisites
- Java 17
- Node.js 20+
- PostgreSQL with `pgvector` (or a Neon database)
- Docker Desktop (for the local monitoring stack)

### Environment Variables

Copy `.env.example` to `.env` (never commit `.env`) and populate:

| Variable | Description |
| --- | --- |
| `DATABASE_URL` | PostgreSQL/Neon JDBC URL (`jdbc:postgresql://host/db?sslmode=require`) or `postgresql://...` URI (auto-converted on startup) |
| `DATABASE_USERNAME` | Database username (when using JDBC URL without embedded credentials) |
| `DATABASE_PASSWORD` | Database password (when using JDBC URL without embedded credentials) |
| `GEMINI_API_KEY` | Google AI Studio Gemini API key |
| `JWT_SECRET` | Random 256-bit secret for signing JWTs |
| `GOOGLE_CLIENT_ID` | Google OAuth2 Web Client ID |
| `GOOGLE_CLIENT_SECRET` | Google OAuth2 Web Client Secret |
| `FRONTEND_URL` | Frontend origin without trailing slash (e.g. `http://localhost:5173`) |
| `VITE_API_URL` | Frontend env var: backend origin **without** `/api` (e.g. `http://localhost:8080`) |
| `GRAFANA_ADMIN_PASSWORD` | Optional local Grafana admin password (default `admin`) |

### Run Local Monitoring Stack (Prometheus + Grafana)

```bash
cp .env.example .env
# Edit .env with your local/Neon credentials and API key
docker compose up --build
```

The Compose stack runs the backend with `SPRING_PROFILES_ACTIVE=local`, which activates `LocalPrometheusSecurityConfig` so `/actuator/prometheus` is scrapeable locally while staying strictly protected in production.

- Backend: `http://localhost:8080/actuator/health`
- Prometheus: `http://localhost:9090` (Targets should show `spring-boot-backend` as `UP`)
- Grafana: `http://localhost:3001` (login `admin` / `GRAFANA_ADMIN_PASSWORD`), add Prometheus data source `http://prometheus:9090`, and import a Spring Boot JVM/HTTP dashboard.

> _Grafana dashboard screenshot placeholder: add screenshot after local demo._

## DevSecOps & CI/CD Pipeline

Three workflows live under `.github/workflows/`:

1. **`ci-cd.yml`** — Runs on push/PR to `main`:
   - `backend-build`: Maven `clean verify` + Docker image build
   - `frontend-build`: `npm ci`, `npm run lint`, `npm run test`, `npm run build`
   - `gitleaks`: full git history secret scan (`gitleaks/gitleaks-action` pinned to full commit SHA for `v3.0.0`)
   - `trivy`: container image + `./backend` filesystem CVE scan (`aquasecurity/trivy-action` pinned to full commit SHA `57a97c7e7821a5776cebc9bb87c984fa69cba8f1` for `v0.35.0`, the safe release per GHSA-69fq-xp46-6x23). Starts **report-only** (`exit-code: "0"`); flip to `"1"` after resolving findings to block deploys.
   - `deploy-backend` / `deploy-frontend`: triggered **only on push to `main`**, with `needs: [backend-build, frontend-build, gitleaks, trivy]` and `curl -f -X POST` against Render deploy hooks.
2. **`codeql.yml`** — Native Java SAST scan on push/PR to `main` and weekly schedule. Make `Analyze Java Backend` a required status check in GitHub Branch Protection rules for `main`.
3. **`keep-alive.yml`** — Separate scheduled workflow (`*/10 3-13 * * 1-5` UTC, ~09:00–19:29 IST weekdays) that pings `${RENDER_BACKEND_URL}/actuator/health`.

### Required GitHub Actions Secrets
- `RENDER_BACKEND_DEPLOY_HOOK_URL`
- `RENDER_FRONTEND_DEPLOY_HOOK_URL`
- `RENDER_BACKEND_URL` (e.g. `https://your-backend.onrender.com`)
- `VITE_API_URL` (e.g. `https://your-backend.onrender.com` — **no** `/api`)

## Deployment (Render + Neon)
- **Database (Neon):** Create a PostgreSQL project. Hibernate creates JPA tables automatically (`ddl-auto: update`), and `PgvectorSchemaInitializer` enables `vector` and creates `resume_chunks` + HNSW cosine index. Verify with `backend/src/main/resources/db/manual/neon-pgvector-verification.sql`.
- **Backend (Render Web Service):** Docker runtime, root directory `backend`, **disable Render auto-deploy** so GitHub Actions gates every deploy, health check path `/actuator/health`, set `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`, `GEMINI_API_KEY`, `JWT_SECRET`, `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `FRONTEND_URL`.
- **Frontend (Render Static Site):** Root directory `frontend`, build command `npm run build`, publish directory `dist`, set `VITE_API_URL` (no `/api`), and add SPA rewrite rule `/*` -> `/index.html` (Rewrite).
- **Google OAuth2:** Add `https://your-backend.onrender.com/login/oauth2/code/google` as an authorized redirect URI.
