# ⚡ OpsPilot AI — AI-Powered Incident Management & Operations Platform

<p align="center">
  <strong>Incident response · SLA tracking · Knowledge retrieval · AI-assisted troubleshooting</strong>
</p>

<p align="center">
  <a href="https://opspilot-ai.karanjotxsingh05.workers.dev"><strong>🚀 Live Application</strong></a> ·
  <a href="https://opspilot-backend-zl7b.onrender.com/actuator/health/readiness">API Readiness</a> ·
  <a href="https://github.com/karanjot140506/opspilot-ai">Source Code</a> ·
  <a href="https://github.com/karanjot140506/opspilot-ai/issues">Issues</a>
</p>

<p align="center">
  <img alt="Java 21" src="https://img.shields.io/badge/Java-21-orange?logo=openjdk">
  <img alt="Spring Boot 4.1.2" src="https://img.shields.io/badge/Spring%20Boot-4.1.2-brightgreen?logo=springboot">
  <img alt="Spring AI 2.0.2" src="https://img.shields.io/badge/Spring%20AI-2.0.2-6DB33F">
  <img alt="React 19" src="https://img.shields.io/badge/React-19-61DAFB?logo=react">
  <img alt="TypeScript 6" src="https://img.shields.io/badge/TypeScript-6-3178C6?logo=typescript">
  <img alt="PostgreSQL + pgvector" src="https://img.shields.io/badge/PostgreSQL-pgvector-4169E1?logo=postgresql">
  <img alt="Docker" src="https://img.shields.io/badge/Docker-containerized-2496ED?logo=docker">
</p>

OpsPilot is a full-stack IT operations platform designed to help teams manage incidents, coordinate responders, monitor service-level deadlines, and retrieve operational knowledge. It combines a React dashboard, a stateless Spring Boot REST API, PostgreSQL, and a retrieval-augmented AI assistant.

> **Project type:** Full-stack engineering / DevOps / applied AI  
> **Primary themes:** REST API design, authentication and authorization, relational data modelling, vector search, document ingestion, background scheduling, containerization, CI, and cloud deployment.

---

## Contents

<details open>
<summary><strong>Explore this README</strong></summary>

- [Live deployment](#live-deployment)
- [Problem and solution](#problem-and-solution)
- [Features](#features)
- [Technology stack](#technology-stack)
- [Architecture and system design](#architecture-and-system-design)
- [Core workflows](#core-workflows)
- [Database and data design](#database-and-data-design)
- [AI and RAG design](#ai-and-rag-design)
- [Backend engineering concepts](#backend-engineering-concepts)
- [Operating systems and networking concepts](#operating-systems-and-networking-concepts)
- [Security design](#security-design)
- [Deployment and DevOps](#deployment-and-devops)
- [Run locally](#run-locally)
- [Testing and CI](#testing-and-ci)
- [Repository structure](#repository-structure)
- [Engineering trade-offs and future improvements](#engineering-trade-offs-and-future-improvements)
- [Resume-ready project summary](#resume-ready-project-summary)
- [Interview discussion guide](#interview-discussion-guide)
- [License](#license)

</details>

---

## Live deployment

| Layer | Technology / provider | Deployment |
|---|---|---|
| Frontend | React + Vite on Cloudflare Workers | [Open OpsPilot](https://opspilot-ai.karanjotxsingh05.workers.dev) |
| Backend API | Spring Boot Docker service on Render | [Backend readiness endpoint](https://opspilot-backend-zl7b.onrender.com/actuator/health/readiness) |
| Database | Supabase-managed PostgreSQL + pgvector | Managed database; credentials are intentionally not published |
| Source and CI | GitHub | [Repository](https://github.com/karanjot140506/opspilot-ai) |

**Deployment note:** The backend currently uses a free hosting plan and may need time to wake after inactivity. The frontend performs a backend warm-up request before login to reduce first-request delay. A successful health response confirms service readiness, not the correctness of every application workflow.

## Problem and solution

IT operations teams often have incident records, responder assignments, runbooks, and troubleshooting conversations spread across separate tools. That makes it harder to maintain context and respond consistently.

OpsPilot brings several parts of that workflow into one application:

1. Record incidents with severity, priority, service, and ownership.
2. Coordinate responders through assignments, comments, and activity history.
3. Track resolution deadlines and escalation state.
4. Store operational runbooks and search their content semantically.
5. Use an AI assistant to answer from retrieved documentation, while clearly labelling general guidance when no matching internal content is found.

## Features

<details open>
<summary><strong>1. Incident management and responder coordination</strong></summary>

- Create incidents with service, severity, and priority.
- Assign incidents to team members.
- Update incident status and priority according to role permissions.
- Add comments and maintain an incident activity timeline.
- Search, filter, and sort incident records.
- View dashboard metrics, team workload, and resolution statistics.
- Persist incident and notification state in PostgreSQL.

</details>

<details>
<summary><strong>2. SLA tracking and automated escalation</strong></summary>

- Track incident resolution deadlines and escalation state.
- Represent SLA status as on-track, at-risk, breached, or completed in the application workflow.
- Run a scheduled overdue-incident scan every minute.
- Process escalation inside a database transaction.
- Use a pessimistic row lock when loading an incident for escalation, reducing the chance that concurrent workers process the same incident simultaneously.
- Apply guards for resolved incidents, exhausted escalation, missing deadlines, and recently processed incidents.

</details>

<details>
<summary><strong>3. Authentication, authorization, and administration</strong></summary>

- Register and log in using email/password credentials.
- Hash passwords with BCrypt.
- Issue signed JWT access tokens and validate them on protected API requests.
- Use stateless Spring Security sessions.
- Support **ADMIN**, **MANAGER**, and **ENGINEER** roles.
- Restrict administrative operations and sensitive incident/knowledge actions on the backend.
- Allow administrators to manage user roles and account status.

</details>

<details>
<summary><strong>4. Operational knowledge base and document ingestion</strong></summary>

- Upload PDF and TXT runbooks.
- Validate file extension, PDF signature, UTF-8 text, and file size.
- Extract PDF text with Apache PDFBox.
- Split extracted text into overlapping chunks.
- Generate an embedding for each chunk and persist the document/chunk data.
- Refresh the document library and allow authorized administrators to delete documents.
- Enforce ingestion bounds to limit resource consumption.

**Configured ingestion bounds:** 10 MB maximum file size, 250 PDF pages, 500,000 extracted characters, and 750 chunks. Chunking uses a target of approximately 1,000 characters with 200 characters of overlap.

</details>

<details>
<summary><strong>5. Retrieval-augmented AI assistant</strong></summary>

- Convert a user question into an embedding.
- Retrieve semantically similar knowledge chunks using PostgreSQL pgvector.
- Use a similarity threshold to filter weak matches.
- Provide the most relevant retrieved context to the chat model.
- Include source document names in knowledge-grounded answers.
- Fall back to clearly labelled general IT/SRE guidance if no relevant internal document is retrieved.
- Avoid presenting generic model output as company-specific policy.
- Return safe upstream-provider errors rather than exposing credentials or raw provider responses.

</details>

<details>
<summary><strong>6. Notifications and operational visibility</strong></summary>

- Create and retrieve user notifications.
- Persist read/unread state.
- Expose liveness and readiness health endpoints.
- Include correlation IDs in backend logs to help trace requests.
- Apply bounded request rate limits to login, registration, and selected AI/knowledge endpoints.

</details>

---

## Technology stack

### Frontend

| Technology | Purpose |
|---|---|
| React 19 | Component-based user interface |
| TypeScript 6 | Static typing for frontend code |
| Vite 8 | Development server and production bundler |
| React Markdown | Rendering formatted AI responses |
| Oxlint | Frontend linting |
| Fetch-based API modules | Communication with the backend REST API |

### Backend

| Technology | Purpose |
|---|---|
| Java 21 | Backend language and runtime |
| Spring Boot 4.1.2 | Application framework and dependency management |
| Spring WebMVC | REST endpoints and HTTP request handling |
| Spring Security | Authentication and authorization filters |
| Spring Data JPA / Hibernate | ORM and relational persistence |
| Spring JDBC | Parameterized vector-search SQL |
| Spring Validation | Request validation support |
| Spring Actuator | Liveness and readiness health endpoints |
| Spring AI 2.0.2 | Chat model and embedding integration |
| JJWT 0.12.6 | JWT creation and verification |
| BCrypt | Password hashing |
| Apache PDFBox 3.0.5 | PDF text extraction |
| Maven Wrapper | Reproducible Java build and test commands |

### Data and AI

| Technology | Purpose |
|---|---|
| PostgreSQL | Primary relational database |
| pgvector | Vector storage and similarity search |
| Flyway | Versioned database schema migrations |
| Gemini chat model configuration | Cloud AI answer generation |
| Gemini embedding model configuration | Cloud embedding generation |
| Ollama | Local development model provider |
| gemini-embedding-001 | Configured cloud embedding model (768 dimensions) |
| llama3.2:3b | Configured local chat model |
| nomic-embed-text | Configured local embedding model |

The active Render profile configures Google Gemini chat and embeddings. The default local profile selects Ollama. Model availability and provider quotas depend on the configured provider account and deployment environment.

### DevOps and infrastructure

| Technology | Purpose |
|---|---|
| Docker | Container images for backend and frontend |
| Docker Compose | Local multi-container development |
| GitHub Actions | Automated backend and frontend checks |
| Cloudflare Workers | Frontend hosting |
| Render | Backend hosting |
| Supabase | Managed PostgreSQL hosting |

---

## Architecture and system design

### High-level architecture

The application follows a browser-to-API architecture. The frontend communicates with a stateless REST backend over HTTPS. The backend applies authentication and business rules, then accesses PostgreSQL for transactional data and vector retrieval.

~~~mermaid
flowchart TB
    USER[User / Operations Engineer]
    subgraph EDGE[Frontend delivery]
      CF[Cloudflare Workers]
      SPA[React + TypeScript SPA]
      CF --> SPA
    end
    subgraph APP[Backend application]
      API[Spring Boot REST API]
      SEC[Spring Security + JWT filters]
      SVC[Service layer]
      INC[Incident / SLA / Notification modules]
      KB[Knowledge ingestion / retrieval]
      LLM[Spring AI model integration]
      API --> SEC --> SVC
      SVC --> INC
      SVC --> KB
      KB --> LLM
    end
    DB[(Supabase PostgreSQL)]
    VEC[(pgvector embeddings)]
    USER --> CF
    SPA -->|HTTPS / JSON| API
    INC --> DB
    KB --> DB
    KB --> VEC
    LLM -->|Chat and embedding requests| MODEL[Gemini or local Ollama]
~~~

### Backend request lifecycle

1. The browser sends an HTTP request to the API.
2. The correlation-ID filter associates a request identifier with the request/log context.
3. The JWT filter reads and validates a bearer token when present.
4. Spring Security checks route-level and role-based authorization.
5. The controller validates input and delegates to a service.
6. The service applies business rules and uses repositories/JPA/JDBC.
7. PostgreSQL persists or retrieves the data.
8. The API returns a structured HTTP response.

### Architectural style

The backend is organized as a modular monolith with a layered structure:

| Layer | Responsibility |
|---|---|
| Controller | HTTP routes, request/response DTOs, status codes |
| Service | Business logic, workflow orchestration, transactions |
| Repository | Database access through JPA or JDBC |
| Entity | Persistent domain model |
| DTO | Explicit API input/output contracts |
| Configuration / filters | Security, CORS, rate limits, health and model configuration |

This keeps the project deployable as one backend service while separating domain responsibilities into packages such as authentication, incidents, teams, notifications, and AI/knowledge.

### Core system design decisions

| Concern | Current design | Reason |
|---|---|---|
| API style | REST over HTTP/JSON | Simple browser-to-server integration |
| Application shape | Modular monolith | Lower operational complexity than multiple microservices for this project size |
| Authentication | Stateless JWT bearer tokens | No server-side HTTP session required for each authenticated request |
| Authorization | Role checks in Spring Security | Enforce access rules at the API boundary |
| Primary persistence | PostgreSQL | Relational consistency for users, incidents, assignments, comments, and notifications |
| Vector retrieval | pgvector in the same PostgreSQL database | Keep embeddings close to document metadata and avoid a separate vector service |
| Schema evolution | Flyway migrations | Track and apply ordered database changes |
| Escalation | Scheduled scan plus transactional row lock | Automate overdue processing and protect an individual incident from concurrent updates |
| AI fallback | Explicit general-guidance mode | Avoid claiming an answer came from internal documentation when retrieval returned no relevant chunks |
| Health | Separate liveness/readiness probes | Distinguish process health from dependency readiness |

---

## Core workflows

### Incident lifecycle

~~~mermaid
stateDiagram-v2
    [*] --> Created
    Created --> Assigned
    Assigned --> InProgress
    InProgress --> Resolved
    Created --> InProgress
    Assigned --> Resolved
    InProgress --> EscalationDue
    EscalationDue --> InProgress
    EscalationDue --> Resolved
    Resolved --> [*]
~~~

The exact allowed transitions and actions are enforced by backend services and role rules. The diagram is a conceptual overview of the operational lifecycle, not a substitute for the implementation's transition validation.

### Knowledge document ingestion

~~~mermaid
flowchart TD
    FILE[PDF or TXT upload] --> VALIDATE[Validate extension, signature, size and encoding]
    VALIDATE --> EXTRACT[Extract text]
    EXTRACT --> BOUNDS[Enforce page and extracted-text limits]
    BOUNDS --> CHUNK[Normalize and split into overlapping chunks]
    CHUNK --> EMBED[Generate an embedding for each chunk]
    EMBED --> SAVE[Persist document, chunks and vectors]
    SAVE --> READY[Document marked COMPLETED]
~~~

The ingestion path is synchronous in the current implementation: the request waits while text is extracted, chunked, and embedded. The service applies configured limits and persists the completed document/chunks after embeddings have been generated.

### Knowledge question and answer (RAG)

~~~mermaid
sequenceDiagram
    actor User
    participant UI as React UI
    participant API as Spring Boot API
    participant Search as Knowledge Search
    participant DB as PostgreSQL + pgvector
    participant Model as Chat Model

    User->>UI: Ask operational question
    UI->>API: POST question
    API->>Search: Generate question embedding
    Search->>DB: Similarity search
    DB-->>Search: Ranked candidate chunks
    Search-->>API: Relevant chunks (up to 5)
    alt Relevant chunks found
        API->>Model: Question + retrieved context
        Model-->>API: Context-grounded answer
        API-->>UI: Answer + knowledge-base provenance
    else No relevant chunks
        API->>Model: General-guidance prompt + question
        Model-->>API: General IT/SRE guidance
        API-->>UI: Answer + general-guidance provenance
    end
    UI-->>User: Render answer and source/provenance
~~~

### Retrieval details

- A question embedding is generated using the active embedding provider.
- The repository orders chunks by pgvector cosine distance using the PostgreSQL &lt;=&gt; operator.
- The service requests a bounded candidate pool, filters by a configured similarity threshold of **0.60**, and returns up to **5** relevant chunks for the answer.
- The chat model receives the question and retrieved document context.
- If retrieval returns no matching chunks, the system switches to a separate general-guidance prompt and labels the answer accordingly.

**Embedding compatibility:** Vectors produced by different embedding models should not be mixed in one similarity space. If the embedding model changes, existing documents should be re-embedded consistently before retrieval is switched to the new model.

---

## Database and data design

PostgreSQL is the system of record. JPA entities and Flyway migrations manage the relational schema; pgvector stores embeddings used by semantic knowledge retrieval.

The current migration history contains 13 ordered migrations. The main domain tables include:

| Table / area | Responsibility |
|---|---|
| users | User identity, credentials and roles |
| team_members | Team-member records and skills |
| incidents | Incident details, ownership, status, priority and SLA/escalation fields |
| incident_comments | Discussion attached to incidents |
| incident_activities | Incident activity/audit timeline |
| notifications | User notifications and read state |
| knowledge_documents | Uploaded document metadata and processing status |
| knowledge_chunks | Extracted text chunks and vector embeddings |
| flyway_schema_history | Applied migration tracking |

### Data consistency concepts

- **Relational integrity:** domain records are stored in PostgreSQL rather than being held only in frontend state.
- **Transactions:** multi-step business operations can be grouped so database changes commit or roll back together.
- **Pessimistic locking:** overdue incident processing loads the target incident with a write lock before applying escalation.
- **Schema versioning:** Flyway applies ordered SQL migrations; Hibernate is configured to validate the mapped schema rather than automatically modifying it.
- **Parameterized SQL:** vector-search query values are passed as parameters rather than concatenated into SQL.
- **Vector similarity:** pgvector compares embeddings using cosine distance ordering.

---

## AI and RAG design

OpsPilot uses a retrieval-augmented generation approach instead of sending every question to a model without internal context.

### RAG pipeline

1. **Ingestion:** accept and validate a PDF/TXT runbook.
2. **Extraction:** read text from the document.
3. **Chunking:** normalize whitespace and split text into chunks of approximately 1,000 characters with 200 characters of overlap. The overlap helps preserve context across chunk boundaries.
4. **Embedding:** transform each chunk into a numerical vector through the selected embedding model.
5. **Storage:** persist chunk text, document metadata, and vector data in PostgreSQL/pgvector.
6. **Query embedding:** embed the user's question in the same vector space.
7. **Similarity search:** rank stored chunks by vector distance and filter weak matches.
8. **Generation:** send the question and retrieved context to the chat model.
9. **Provenance:** distinguish knowledge-base answers from general AI guidance.

### Why chunk overlap?

If a paragraph or procedure is split exactly at a chunk boundary, the next chunk may lose context from the previous one. A 200-character overlap repeats a small amount of surrounding text to improve the chance that a retrieved chunk contains the relevant context.

### Why provenance labels?

An AI answer can sound confident even when internal documentation does not contain the answer. OpsPilot therefore distinguishes:
- **Knowledge-base answer:** relevant chunks were retrieved and supplied to the model.
- **General AI guidance:** retrieval found no relevant chunks, so the model was asked for generic industry guidance.

The second mode must not be treated as an approved company-specific procedure.

---

## Backend engineering concepts

| Concept | How it appears in OpsPilot |
|---|---|
| Dependency injection | Spring-managed controllers, services, repositories, filters and configuration |
| Separation of concerns | Controller/service/repository layers and domain-oriented packages |
| DTOs | Request and response objects separate API contracts from persistence entities |
| ORM | Spring Data JPA/Hibernate maps Java entities to relational tables |
| Direct SQL | JdbcTemplate is used for the pgvector similarity query |
| Transactions | Service methods define transaction boundaries for database operations |
| Concurrency control | Pessimistic row locking protects an incident during escalation |
| Scheduling | Spring's scheduled task scans for overdue incidents every 60 seconds |
| Input validation | Request validation and explicit document/file bounds |
| Exception handling | Centralized API error handling and safe provider-failure responses |
| Observability | Correlation IDs, structured application logs, and Actuator health probes |
| Rate limiting | Fixed-window, per-process limits for authentication and selected AI endpoints |
| Configuration management | Environment variables and Spring profiles separate local and hosted configuration |
| Database migration | Flyway maintains schema history across deployments |

### Rate-limit policy in the current implementation

The backend includes a bounded in-memory fixed-window limiter:

| Request group | Current limit |
|---|---:|
| Login | 5 requests per minute per remote address |
| Registration | 5 requests per minute per remote address |
| Selected AI and knowledge POST endpoints | 10 requests per minute per remote address |

The map is capped at 10,000 tracked keys. This is a per-process protection, not a globally coordinated distributed rate limiter.

---

## Operating systems and networking concepts

This project is an application-level system, not an operating-system kernel project. However, its runtime and deployment involve several practical OS and networking concepts that are useful to understand and discuss in interviews.

| OS / systems concept | Practical connection to this project |
|---|---|
| Process lifecycle | The Spring Boot application runs as a JVM process inside a container; the process must start successfully and bind to the platform-provided service port. |
| Threads and concurrency | HTTP requests and scheduled work execute within the JVM's concurrent runtime. Shared in-memory rate-limit state is synchronized when accessed. |
| Mutual exclusion | A synchronized critical section protects updates to the in-memory rate-limit map. |
| Database locks | PostgreSQL row-level locking coordinates concurrent escalation attempts for the same incident. |
| Scheduling | A periodic Spring task runs on a schedule to find overdue incidents. |
| Memory management | The JVM manages heap memory; bounded file size, PDF pages, extracted characters, and chunk counts reduce unbounded ingestion work. |
| I/O | HTTP requests, database queries, document reads, and model-provider calls are I/O operations that can wait on external systems. |
| Networking | The browser and API communicate over HTTP(S); the backend connects to PostgreSQL and AI-provider endpoints over network connections. |
| DNS and TLS | Public service hostnames resolve through DNS, while HTTPS protects traffic in transit between supported endpoints. |
| Containers | Docker packages the application runtime and dependencies into reproducible images. |
| Persistent storage | PostgreSQL volumes preserve local database data across container restarts; hosted persistence is provided by the managed database. |
| Health and failure detection | Liveness and readiness endpoints allow the hosting platform to distinguish a running process from an application ready to serve traffic. |

### Important distinction: local synchronization vs distributed coordination

The in-memory rate limiter uses synchronization only inside one JVM process. It does **not** coordinate limits across multiple backend instances. Similarly, a scheduled task can run in every application instance if the service is scaled horizontally. The database row lock helps protect an individual incident update, but a production multi-instance scheduler should use distributed scheduling/leader coordination or a durable work queue.

---

## Security design

Security controls implemented in the application include:

- BCrypt password hashing.
- Signed JWT bearer tokens with an expiration.
- Stateless Spring Security session management.
- Role-based route authorization for ADMIN, MANAGER, and ENGINEER operations.
- Explicit CORS origin configuration; wildcard origins are rejected by application configuration.
- Security response headers including content-type protection, frame denial, referrer policy, permissions policy, and a restrictive content-security-policy baseline.
- Rate limits on selected sensitive and expensive POST endpoints.
- File-type/signature checks and bounded document ingestion.
- Safe AI provider error handling and secret values supplied through environment configuration.
- Health details restricted to authorized administrators; public health probes expose status only.

**Security note:** This repository documents application-level controls, not a formal security certification. Review hosting access, database privileges, backups, secret rotation, dependency updates, and organizational security requirements before production-critical use.

---

## Deployment and DevOps

### Hosted topology

~~~mermaid
flowchart LR
    GIT[GitHub main branch]
    CI[GitHub Actions CI]
    CF[Cloudflare Workers<br/>Frontend]
    RENDER[Render<br/>Spring Boot Docker service]
    SUPA[Supabase<br/>PostgreSQL + pgvector]
    GEM[Gemini API]

    GIT --> CI
    GIT --> CF
    GIT --> RENDER
    CF -->|HTTPS API requests| RENDER
    RENDER --> SUPA
    RENDER --> GEM
~~~

### Frontend deployment — Cloudflare Workers

The frontend is built with Vite and deployed to Cloudflare Workers.

- Repository: karanjot140506/opspilot-ai
- Root directory: frontend
- Build command: npm run build
- Deploy command configured in the Cloudflare build: npx wrangler deploy
- Build-time API setting: VITE_API_BASE_URL, pointing to the backend API origin.

### Backend deployment — Render

The backend is deployed as a Docker-based Render web service.

- Repository: karanjot140506/opspilot-ai
- Root directory: backend/
- Dockerfile: backend/Dockerfile
- Runtime: Java 21 JRE container
- Hosted Spring profile: render
- Health paths: /actuator/health/liveness and /actuator/health/readiness

The backend Dockerfile uses a multi-stage build: Maven compiles/packages the application with Java 21, then the resulting JAR is copied into a smaller Java 21 JRE image. The final container runs as a non-root user.

### Database deployment — Supabase

- Managed PostgreSQL database.
- pgvector extension enabled for vector embeddings.
- Flyway migrations apply schema changes.
- Hibernate schema mode is set to validate, so application startup checks the mapped schema rather than generating schema changes automatically.

### Environment configuration

Configure secrets in the relevant hosting provider's environment settings. Never commit real secret values.

| Variable | Purpose |
|---|---|
| VITE_API_BASE_URL | Frontend API origin at build time |
| SPRING_PROFILES_ACTIVE | Selects the hosted Spring profile, such as render |
| SPRING_DATASOURCE_URL | PostgreSQL JDBC connection URL |
| DB_USERNAME / DB_PASSWORD | Database credentials |
| JWT_SECRET | Base64-encoded JWT signing secret |
| JWT_EXPIRATION_MS | Token lifetime override |
| CORS_ALLOWED_ORIGINS | Comma-separated trusted browser origins |
| GEMINI_API_KEY | Google Gemini provider credential |
| OLLAMA_BASE_URL | Local Ollama service URL |
| OLLAMA_CHAT_MODEL | Local chat model selection |
| OLLAMA_EMBEDDING_MODEL | Local embedding model selection |

### Health checks

- Liveness: [Backend liveness](https://opspilot-backend-zl7b.onrender.com/actuator/health/liveness)
- Readiness: [Backend readiness](https://opspilot-backend-zl7b.onrender.com/actuator/health/readiness)

Liveness indicates whether the application process is alive. Readiness includes the database dependency and indicates whether the service is ready to accept normal traffic.

---

## Run locally

### Prerequisites

- Git
- Java 21
- Node.js 22 (matches the CI frontend runtime)
- npm
- Docker and Docker Compose
- An Ollama installation/model for local AI features, or an appropriately configured cloud AI provider

### 1. Clone the repository

~~~bash
git clone https://github.com/karanjot140506/opspilot-ai.git
cd opspilot-ai
~~~

### 2. Configure local infrastructure

~~~bash
cp infrastructure/.env.example infrastructure/.env
~~~

Edit infrastructure/.env and set unique local values for the required database and JWT variables. Do not reuse production credentials.

Start PostgreSQL:

~~~bash
docker compose --env-file infrastructure/.env -f infrastructure/docker-compose.yml up -d postgres
~~~

The PostgreSQL container uses the pgvector-enabled PostgreSQL 17 image and a persistent Docker volume.

### 3. Start the backend

In a terminal:

~~~bash
cd backend
./mvnw spring-boot:run
~~~

On Windows:

~~~powershell
.\mvnw.cmd spring-boot:run
~~~

The API uses port 8080 by default. Flyway applies pending migrations during application startup.

For local AI, start Ollama and ensure the configured chat and embedding models are available. The default local model configuration is defined in application.properties.

### 4. Start the frontend

Open a second terminal:

~~~bash
cd frontend
npm ci
~~~

Create frontend/.env.local:

~~~dotenv
VITE_API_BASE_URL=http://localhost:8080
~~~

Start the development server:

~~~bash
npm run dev
~~~

Vite normally serves the frontend at http://localhost:5173.

### Optional: run the complete Docker Compose stack

After configuring infrastructure/.env:

~~~bash
docker compose --env-file infrastructure/.env -f infrastructure/docker-compose.yml up --build -d
~~~

Stop the stack while preserving the database volume:

~~~bash
docker compose --env-file infrastructure/.env -f infrastructure/docker-compose.yml down
~~~

Do not add -v unless you intentionally want to delete the local database volume and its data.

---

## Testing and CI

### Run backend verification

~~~bash
cd backend
./mvnw -B verify
~~~

The backend verification uses Java 21 and a PostgreSQL 17 pgvector service in GitHub Actions. The CI workflow enables the vector extension before running Maven verification.

### Run frontend checks

~~~bash
cd frontend
npm ci
npm run lint
npm run build
~~~

### Continuous integration workflow

GitHub Actions runs on pushes to main and phase-* branches, and on pull requests targeting main.

| Job | Environment | Checks |
|---|---|---|
| Backend tests | Ubuntu, Java 21, PostgreSQL 17 + pgvector | Maven verify |
| Frontend build and lint | Ubuntu, Node.js 22 | npm ci, npm run lint, npm run build |

---

## Repository structure

~~~text
opspilot-ai/
├── .github/
│   └── workflows/
│       └── ci.yml
├── backend/
│   ├── Dockerfile
│   ├── mvnw
│   └── src/
│       ├── main/java/opspilot_backend/
│       │   ├── auth/          # JWT, Spring Security, users and admin
│       │   ├── incident/      # Incident lifecycle, SLA and escalation
│       │   ├── team/          # Team member management
│       │   ├── notification/  # User notifications
│       │   ├── ai/            # AI, ingestion, embeddings and retrieval
│       │   └── common/        # Shared configuration, errors and logging
│       ├── main/resources/
│       │   └── db/migration/  # Flyway SQL migrations
│       └── test/              # Backend tests
├── frontend/
│   ├── Dockerfile
│   ├── package.json
│   └── src/
│       ├── api/               # Frontend API clients
│       └── components/        # UI components and workflows
└── infrastructure/
    ├── .env.example
    ├── docker-compose.yml
    └── postgres/init/         # PostgreSQL extension initialization
~~~

---

## Engineering trade-offs and future improvements

A good system design README should explain not only what exists, but also where the current design can evolve. These are known trade-offs and potential next steps; they are **not claims that the features are already implemented**.

| Area | Current implementation / trade-off | Possible next step |
|---|---|---|
| Rate limiting | In-memory and per backend process | Shared Redis-backed distributed rate limiter |
| Scheduled escalation | In-process scheduled scan | Distributed scheduler/leader election or durable queue with worker consumers |
| Document ingestion | Synchronous extraction and sequential embedding calls | Background job queue, retry policy, progress tracking and dead-letter handling |
| AI provider calls | Synchronous request/response path | Explicit timeouts, bounded retries, circuit breaker and asynchronous UX where appropriate |
| Vector retrieval | Bounded top-candidate search and similarity threshold | Evaluate HNSW/IVFFlat indexing, relevance tests and model-version metadata as corpus grows |
| Observability | Correlation IDs, application logs and health probes | Metrics, tracing, dashboards, alerting and service-level objectives |
| Availability | Current practical hosted deployment | Multiple instances, health-aware rollout, backups, restore drills and disaster recovery |
| Security | Application authentication and role checks | Formal threat modelling, security testing, audit review and least-privilege database roles |
| File storage | Document metadata/chunks are persisted in PostgreSQL | Object storage for original files if retention and download requirements grow |

### Known limitations

- The current hosted environment is a practical project deployment, not a high-availability or compliance-certified system.
- Free-tier hosting may introduce cold starts.
- The in-memory rate limiter is not shared between backend instances.
- A multi-instance deployment needs explicit coordination for scheduled escalation tasks.
- Embeddings from different models must not be mixed in the same vector search space.
- The starter runbooks are generic examples. They should be replaced or supplemented with organization-approved procedures before use in real incident response.
- No formal load-test results or performance benchmarks are claimed in this README.

---

## Resume-ready project summary

The following is a concise, editable summary you can adapt for your resume. Keep only the points you can confidently explain in an interview.

**OpsPilot AI | Full-Stack Incident Management & AI Knowledge Platform**  
*Java 21, Spring Boot, Spring Security, React, TypeScript, PostgreSQL, pgvector, Spring AI, Docker, GitHub Actions, Cloudflare Workers, Render, Supabase*

- Built a full-stack IT operations platform for incident tracking, team assignment, SLA monitoring, notifications, and administrative role management.
- Developed stateless REST APIs using Spring Boot, Spring Security, JWT authentication, BCrypt password hashing, and role-based authorization.
- Implemented a document-ingestion and RAG pipeline that extracts PDF/TXT content, creates overlapping text chunks, generates embeddings, and retrieves relevant runbook context using PostgreSQL pgvector.
- Designed incident escalation processing with scheduled overdue checks, transactional service logic, and pessimistic database row locking.
- Containerized application services with Docker and configured GitHub Actions CI for Java backend verification and frontend lint/build checks.
- Deployed the frontend, backend, and managed database using Cloudflare Workers, Render, and Supabase.

**Do not add unmeasured claims** such as “handles millions of users,” “99.99% uptime,” “reduced MTTR by 40%,” or “production-grade distributed architecture” unless you have measured evidence.

---

## Interview discussion guide

These are useful topics to prepare when presenting this project:

<details>
<summary><strong>Why use a modular monolith instead of microservices?</strong></summary>

For this project's scope, a modular monolith keeps deployment and local development straightforward. Domain packages and service boundaries preserve separation of concerns without adding service discovery, distributed tracing, network hops, and multiple deployment pipelines. Independent services can be extracted later if scaling or team boundaries justify the operational cost.

</details>

<details>
<summary><strong>Why PostgreSQL and pgvector?</strong></summary>

PostgreSQL stores the transactional entities and the knowledge chunks. pgvector adds vector similarity search in the same database, reducing the number of infrastructure components and keeping document metadata close to its embeddings. A dedicated vector database may become useful if retrieval scale or workload isolation requires it.

</details>

<details>
<summary><strong>How does the RAG pipeline reduce unsupported AI claims?</strong></summary>

The retrieval service searches the knowledge base first. When relevant chunks are found, the answer prompt is constrained to that context and the response carries knowledge-base provenance. When no chunks pass the relevance threshold, a separate prompt asks for generic guidance and the answer is labelled as not verified against internal documentation.

</details>

<details>
<summary><strong>How is concurrent escalation handled?</strong></summary>

A scheduled task finds overdue incident IDs. The processor starts a transaction and loads an incident using a pessimistic write lock before checking whether it still needs escalation. This protects updates to that row from concurrent processors. For multiple application instances, the scheduler itself still needs distributed coordination.

</details>

<details>
<summary><strong>What happens when an AI provider is unavailable?</strong></summary>

The backend handles provider failures through a safe application error path and avoids exposing provider credentials or raw upstream response bodies. A production-scale evolution could add measured retry policies, circuit breakers, provider health metrics, and a durable asynchronous workflow.

</details>

<details>
<summary><strong>Which OS and networking concepts can you explain?</strong></summary>

Be prepared to explain JVM processes and threads, synchronized critical sections, database row locks, scheduled work, memory/resource bounds, blocking I/O, HTTP/HTTPS, DNS, container networking, health probes, and persistent volumes. Connect each concept to the actual implementation rather than claiming to have built operating-system internals.

</details>

---

## License

No license has been added yet. Add an appropriate license before redistributing this project.

---

<p align="center">
  <strong>OpsPilot AI</strong><br>
  Better incident workflows. Context-aware operational guidance.
</p>
