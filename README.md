# OpsPilot AI

**AI-assisted IT incident management and operational knowledge platform.**

OpsPilot brings incident tracking, team coordination, SLA visibility, notifications, and runbook-grounded AI assistance into one workspace.

- **Frontend:** React 19, TypeScript, Vite
- **Backend:** Java 21, Spring Boot, Spring Security, Spring Data JPA
- **Database:** PostgreSQL with Flyway migrations and pgvector
- **AI:** Spring AI with cloud Gemini configuration and local Ollama profile
- **Hosting:** Cloudflare Workers (frontend), Render (backend), Supabase PostgreSQL

## Product capabilities

### Incident operations
- Create and track incidents with service, severity, and priority.
- Assign incidents to team members; managers and admins can manage assignments and priority.
- Update incident status and review incident activity history and comments.
- Search, filter, and sort the incident queue.
- View dashboard metrics, team workload, SLA state, and resolution statistics.
- Track SLA states including on-track, at-risk, breached, and completed.
- Review notifications and persist read/unread state.

### Identity and administration
- Register and sign in with JWT-backed sessions.
- Role-based access for **ADMIN**, **MANAGER**, and **ENGINEER**.
- Admin user management: change roles, enable/disable accounts, and delete accounts.
- Protected operations are enforced by backend authorization, not only by frontend visibility.

### AI knowledge assistant
- Ask operational questions against uploaded runbooks and knowledge documents.
- Upload PDF and TXT documents (maximum 10 MB per file); documents are extracted, chunked, embedded, and stored for retrieval.
- Refresh the document list and, for admins, delete documents and their associated chunks.
- Answers distinguish between retrieved OpsPilot knowledge and general AI guidance when no relevant internal document is found.
- AI provider failures are surfaced as safe service errors rather than exposing provider credentials or raw upstream responses.

The included starter runbooks are generic examples. Replace or supplement them with approved, environment-specific operational procedures before relying on them for production incident response.

## Architecture

```text
Browser
  |
  v
React + TypeScript frontend
  |
  | HTTPS /api
  v
Spring Boot REST API
  |-- Authentication and role authorization
  |-- Incident and SLA services
  |-- Notifications and activity history
  |-- Knowledge ingestion and retrieval
  |-- AI answer generation
  |
  v
PostgreSQL + pgvector
```

The frontend uses `VITE_API_BASE_URL` for the backend API origin. The backend uses environment-based configuration for database access, JWT signing, CORS, and AI provider credentials. Keep all secrets in the hosting provider's environment settings; never commit them to Git.

## Production deployment

| Component | Hosting | Address |
|---|---|---|
| Frontend | Cloudflare Workers | [opspilot-ai.karanjotxsingh05.workers.dev](https://opspilot-ai.karanjotxsingh05.workers.dev) |
| Backend | Render | [opspilot-backend-zl7b.onrender.com](https://opspilot-backend-zl7b.onrender.com) |
| Database | Supabase PostgreSQL | Managed project; credentials are not stored in this repository |

Backend health endpoints:
- `/actuator/health/liveness`
- `/actuator/health/readiness`

The deployed backend may take time to wake on a free hosting plan. The frontend warms the backend before login to reduce first-request delays.

## Local development

### Prerequisites
- Java 21
- Node.js and npm
- Docker with Docker Compose (recommended for local PostgreSQL), or PostgreSQL with pgvector installed
- Git

### 1. Clone the repository

```bash
git clone https://github.com/karanjot140506/opspilot-ai.git
cd opspilot-ai
```

### 2. Start PostgreSQL

The repository includes a Compose configuration and pgvector initialization:

```bash
docker compose -f infrastructure/docker-compose.yml up -d postgres
```

For a manually managed PostgreSQL database, install pgvector and enable the `vector` extension before running the backend migrations.

### 3. Configure and start the backend

Set the required environment variables for your local database and JWT secret. Do not reuse production secrets.

```bash
cd backend
./mvnw spring-boot:run
```

On Windows, use `mvnw.cmd spring-boot:run`.

The backend runs on `http://localhost:8080` by default. AI features additionally require a configured local Ollama instance or cloud AI provider, depending on the active Spring profile.

### 4. Configure and start the frontend

In a second terminal:

```bash
cd frontend
npm install
```

Create a local `.env.local` with the backend origin:

```dotenv
VITE_API_BASE_URL=http://localhost:8080
```

Then run:

```bash
npm run dev
```

Vite prints the local frontend address (normally `http://localhost:5173`).

## Verification

Run the backend test suite:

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

## Repository layout

```text
opspilot-ai/
├── .github/workflows/       # CI workflow
├── backend/
│   └── src/
│       ├── main/java/       # API, security, domain and AI services
│       ├── main/resources/  # application config and Flyway migrations
│       └── test/            # unit and integration tests
├── frontend/
│   └── src/
│       ├── api/             # typed API clients
│       └── components/      # dashboard, auth, admin and AI UI
├── infrastructure/          # Docker Compose and PostgreSQL setup
└── README.md
```

## Operational notes

- Back up the database before production schema or data changes, and test restores periodically.
- Use strong, unique JWT and database credentials; rotate credentials if they are exposed.
- Restrict CORS to the exact frontend origin(s) used by the deployment.
- Treat AI output as assistance, not an automatic operational command. Validate proposed actions against your organization's runbooks and change controls.
- Do not upload credentials, access tokens, customer payment data, or other sensitive information into the knowledge base.
- The included starter runbooks are not a substitute for organization-approved procedures.
- The current hosted setup is a practical project deployment, not a high-availability or compliance-certified architecture. Review backups, access policies, monitoring, and recovery objectives before production-critical use.

## License

No license has been added yet. Add an appropriate license before redistributing this project.
