# ⚡ OpsPilot AI

<p align="center">
  <strong>AI-assisted incident management and operational knowledge, in one workspace.</strong>
</p>

<p align="center">
  <a href="https://opspilot-ai.karanjotxsingh05.workers.dev">Open live app</a> ·
  <a href="https://opspilot-backend-zl7b.onrender.com/actuator/health/readiness">Backend health</a> ·
  <a href="https://github.com/karanjot140506/opspilot-ai/issues">Report an issue</a>
</p>

<p align="center">
  <img alt="Java 21" src="https://img.shields.io/badge/Java-21-orange?logo=openjdk">
  <img alt="Spring Boot" src="https://img.shields.io/badge/Spring%20Boot-4.x-brightgreen?logo=springboot">
  <img alt="React" src="https://img.shields.io/badge/React-19-61DAFB?logo=react">
  <img alt="TypeScript" src="https://img.shields.io/badge/TypeScript-blue?logo=typescript">
  <img alt="PostgreSQL" src="https://img.shields.io/badge/PostgreSQL-pgvector-4169E1?logo=postgresql">
</p>

OpsPilot helps engineering and operations teams coordinate incidents, track service-level objectives, manage operational knowledge, and get AI-assisted guidance grounded in uploaded runbooks.

## Navigate

- [Live application](#live-application)
- [What it does](#what-it-does)
- [How it works](#how-it-works)
- [Run locally](#run-locally)
- [Verify changes](#verify-changes)
- [Project structure](#project-structure)
- [Security and operational notes](#security-and-operational-notes)

## Live application

| Component | Service | Link |
|---|---|---|
| Web app | Cloudflare Workers | [Open OpsPilot](https://opspilot-ai.karanjotxsingh05.workers.dev) |
| API | Render | [Readiness health check](https://opspilot-backend-zl7b.onrender.com/actuator/health/readiness) |
| Database | Supabase PostgreSQL | Managed database; connection details remain private |

> **First visit:** The backend may need time to wake on the free hosting plan. The frontend warms it before login. If the first request is slow, wait briefly and retry.

## What it does

<details open>
<summary><strong>Incident management and team operations</strong></summary>

- Create incidents with service, severity, and priority.
- Assign incidents to team members and update status.
- Review comments and chronological activity history.
- Search, filter, and sort the incident queue.
- Monitor dashboard metrics, team workload, SLA state, and resolution statistics.
- Track SLA states: on-track, at-risk, breached, and completed.
- Review notifications and retain read/unread state.

</details>

<details>
<summary><strong>Identity, roles, and administration</strong></summary>

- Register and sign in using JWT-backed sessions.
- Role-based access for **ADMIN**, **MANAGER**, and **ENGINEER**.
- Admin user management: update roles, enable/disable accounts, and delete accounts.
- Authorization is enforced by the backend, not just by hiding frontend controls.

</details>

<details>
<summary><strong>AI knowledge assistant</strong></summary>

- Ask operational questions using uploaded runbooks and knowledge documents.
- Upload PDF and TXT documents (maximum 10 MB per file).
- Extract, chunk, embed, and store documents for retrieval.
- Refresh the document list; admins can delete documents and their associated chunks.
- Answers distinguish retrieved OpsPilot knowledge from general AI guidance when no relevant internal document is found.
- Provider failures are handled with safe service errors rather than exposing credentials or raw upstream responses.

**Knowledge quality matters:** Starter runbooks are generic examples. Replace or supplement them with approved, environment-specific procedures before relying on them during production incidents.

</details>

## How it works

```mermaid
flowchart TD
    U[Operator] --> WEB[React + TypeScript]
    WEB -->|HTTPS / REST| API[Spring Boot API]
    API --> AUTH[Authentication and role authorization]
    API --> INC[Incident, SLA and notification services]
    API --> KB[Knowledge ingestion and retrieval]
    KB --> AI[AI answer generation]
    AUTH --> DB[(PostgreSQL + pgvector)]
    INC --> DB
    KB --> DB
```

**Technology stack**

| Layer | Technologies |
|---|---|
| Frontend | React 19, TypeScript, Vite |
| Backend | Java 21, Spring Boot, Spring Security, Spring Data JPA |
| Persistence | PostgreSQL, Flyway, pgvector |
| AI | Spring AI; Gemini cloud configuration and local Ollama profile |
| Hosting | Cloudflare Workers, Render, Supabase |

The frontend uses `VITE_API_BASE_URL` to locate the backend. Database credentials, JWT signing material, CORS configuration, and AI provider credentials are supplied through environment configuration. Never commit secrets to Git.

## Run locally

### Prerequisites

- Java 21
- Node.js and npm
- Docker Compose (recommended) or PostgreSQL with pgvector
- Git

### 1. Get the code

```bash
git clone https://github.com/karanjot140506/opspilot-ai.git
cd opspilot-ai
```

### 2. Start PostgreSQL

The repository includes a Compose setup with pgvector initialization:

```bash
docker compose -f infrastructure/docker-compose.yml up -d postgres
```

For a separately managed PostgreSQL instance, install pgvector and enable the `vector` extension before starting the backend migrations.

### 3. Start the backend

Configure the local database environment variables and a unique local JWT secret. Do not reuse production credentials.

```bash
cd backend
./mvnw spring-boot:run
```

On Windows, run `mvnw.cmd spring-boot:run`. The API is normally available at `http://localhost:8080`.

AI features also need a reachable Ollama instance or a configured cloud AI provider, depending on the active Spring profile.

### 4. Start the frontend

Open a second terminal:

```bash
cd frontend
npm install
```

Create `frontend/.env.local`:

```dotenv
VITE_API_BASE_URL=http://localhost:8080
```

Then start Vite:

```bash
npm run dev
```

Open the local URL printed by Vite (normally `http://localhost:5173`).

<details>
<summary><strong>Optional: run the full Docker Compose stack</strong></summary>

The Compose configuration also defines the application containers. To use it, copy `infrastructure/.env.example` to `infrastructure/.env`, set unique strong values for `DB_PASSWORD` and `JWT_SECRET`, then run:

```bash
docker compose --env-file infrastructure/.env -f infrastructure/docker-compose.yml up --build -d
```

Keep `infrastructure/.env` private and out of version control. Stop containers without deleting database data:

```bash
docker compose --env-file infrastructure/.env -f infrastructure/docker-compose.yml down
```

Avoid `docker compose down -v` unless you intentionally want to delete the database volume.

</details>

## Verify changes

Run backend tests:

```bash
cd backend
./mvnw test
```

Run frontend lint and production build:

```bash
cd frontend
npm run lint
npm run build
```

GitHub Actions runs backend verification and frontend lint/build checks for pushes to `main` and pull requests targeting `main`.

## Project structure

```text
opspilot-ai/
├── .github/workflows/       # CI workflow
├── backend/
│   └── src/
│       ├── main/java/       # API, security, domain and AI services
│       ├── main/resources/  # configuration and Flyway migrations
│       └── test/            # backend tests
├── frontend/
│   └── src/
│       ├── api/             # typed API clients
│       └── components/      # dashboard, auth, admin and AI UI
├── infrastructure/          # Docker Compose and PostgreSQL setup
└── README.md
```

## Security and operational notes

- Back up the database before schema or data changes; periodically test restoration.
- Use strong, unique credentials and rotate them if exposed.
- Restrict CORS to the exact trusted frontend origin(s).
- Treat AI output as assistance, not an automatic operational command. Validate actions against approved runbooks and change controls.
- Never upload credentials, access tokens, customer payment data, or other sensitive information to the knowledge base.
- Starter runbooks are examples, not organization-approved operating procedures.
- The current hosted setup is a practical project deployment, not a high-availability or compliance-certified architecture. Review backups, access policies, monitoring, and recovery objectives before production-critical use.

## License

No license has been added yet. Add an appropriate license before redistributing this project.

---

<p align="center"><strong>OpsPilot AI</strong><br>Clearer incidents. Better operational handoffs.</p>
