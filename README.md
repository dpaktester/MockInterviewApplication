# Next Round Prep

Role-aware mock interview preparation and assessment platform.

Candidates build a profile (target job role, skills, technologies and exact
years/months of experience), generate an interview matched to that profile,
answer objective, coding and behavioral questions, and receive an explainable
score breakdown. Recruiters run and review assessments; administrators manage
the question bank, catalog and platform settings.

> **Question authoring rule:** candidates and administrators may author
> questions. Candidate-authored questions enter a review/approval workflow
> before they can be served. The recruiter/interviewer role may **not** author
> questions.

---

## Stack

| Layer      | Technology                                                           |
| ---------- | -------------------------------------------------------------------- |
| Backend    | Java 21, Spring Boot 3.3, Spring Security (JWT), Spring Data JPA      |
| Database   | PostgreSQL 16, Flyway migrations                                      |
| Frontend   | React 18, TypeScript, Vite 5, React Router, TanStack Query, Monaco    |
| Packaging  | Multi-stage Dockerfiles, Docker Compose, nginx                        |
| Testing    | JUnit 5, Spring Boot Test, H2 (fast suite), Testcontainers (integration), Vitest, Playwright |

---

## Repository layout

```
next-round-prep/
  backend/        Spring Boot application, Flyway migrations, tests
  frontend/       React + TypeScript SPA
  database/       Database documentation, seed data, migration notes
  code-runner/    Isolated code execution service configuration
  scripts/        Setup, question import and packaging scripts
  question-bank/  Import schema, templates and sample question sets
  e2e/            Playwright end-to-end tests
  docs/           Architecture, database, API, security and ops documentation
  deploy/         Optional reverse-proxy configuration
```

---

## Quick start with Docker

Docker Compose is the documented startup path. In PowerShell, run this from
the project folder (the folder containing `docker-compose.yml`). This copies
`.env.example` to `.env` only if `.env` does not already exist, then builds and
starts the development stack:

```powershell
if (-not (Test-Path .\docker-compose.yml)) {
    throw 'Run this from the project folder containing docker-compose.yml.'
}

# Save the example configuration as .env; never overwrite an existing .env.
if (-not (Test-Path .env)) {
    Copy-Item -Path .env.example -Destination .env
    Write-Host 'Created .env from .env.example. Review the development values before continuing.'
}

# Open .env to change NRP_DB_PASSWORD and set a private NRP_JWT_SECRET.
notepad .env

# Build and start the development stack.
docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d --build

# Check container health/status.
docker compose -f docker-compose.yml -f docker-compose.dev.yml ps
```

To stop the development stack without deleting its database volume:

```powershell
docker compose -f docker-compose.yml -f docker-compose.dev.yml down
```

To start from Bash instead, use:

```bash
if [ ! -f .env ]; then cp .env.example .env; fi
# Edit .env and set NRP_JWT_SECRET (>= 32 characters) and NRP_DB_PASSWORD.
docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d --build
```

| Service            | URL                                      |
| ------------------ | ---------------------------------------- |
| Frontend           | http://localhost:8082                    |
| Backend API        | http://localhost:8080/api                |
| API documentation  | http://localhost:8080/swagger-ui/index.html |
| Health (readiness) | http://localhost:8080/actuator/health/readiness |

The PowerShell stop command above preserves the database volume. To also drop
the database volume, run `docker compose -f docker-compose.yml -f docker-compose.dev.yml down -v`.

PostgreSQL is **not** published to the host in the base or production stack.
The development overlay publishes it on `localhost:5432` for tooling only.

The base stack is deliberately fail-safe: it has **no** default database
password and does **not** load demo data. The development overlay turns
seeding on (`NRP_SEED_DEMO_DATA=true`) and binds the frontend to all
interfaces; the base stack binds it to `127.0.0.1` unless you set
`NRP_FRONTEND_BIND`. Never run the base stack with seeding enabled on a
reachable host — the demo accounts have published passwords.

---

## Local development without Docker

You need JDK 21, Maven 3.9+, Node 20.19+ and a reachable PostgreSQL 16.

**Backend**

```bash
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

The `dev` profile runs Flyway against the database configured by `NRP_DB_*`
and loads demo seed data when `NRP_SEED_DEMO_DATA=true`.

**Frontend**

```bash
cd frontend
npm install
npm run dev
```

Vite serves the SPA on http://localhost:5173 and proxies `/api` to
`http://localhost:8080`, so no CORS configuration is needed for local work.

---

## Test commands

Fast tests need no Docker daemon. The fast backend suite runs against H2 in
PostgreSQL compatibility mode with Hibernate-generated DDL; the schema is
deliberately written in portable SQL so this stays faithful to PostgreSQL.

| Scope                       | Command                                      |
| --------------------------- | -------------------------------------------- |
| Backend unit + slice tests  | `cd backend && mvn test`                      |
| Backend integration (needs Docker) | `cd backend && mvn verify -Pintegration-tests` |
| Backend coverage report     | `cd backend && mvn verify` → `target/site/jacoco` |
| Frontend unit tests         | `cd frontend && npm run test`                 |
| Frontend coverage           | `cd frontend && npm run test:coverage`        |
| Frontend type check + build | `cd frontend && npm run build`                |
| Frontend lint               | `cd frontend && npm run lint`                 |
| End-to-end (needs running stack) | `cd e2e && npm install && npx playwright test` |

Integration tests are tagged `integration` and excluded from `mvn test`, so
the default build never requires a container runtime.

---

## Code execution safety

Candidate code is **never** executed inside the Spring Boot process, the
frontend container or the database container. Execution is delegated to a
separate, isolated runner service over an HTTP provider interface. When no
runner is configured the platform returns a clear `RUNNER_NOT_CONFIGURED`
result instead of silently falling back to in-process execution.

See [`docs/code-execution-security.md`](docs/code-execution-security.md) and
[`code-runner/README.md`](code-runner/README.md).

---

## Configuration

All runtime configuration is environment-driven. `.env.example` is the
authoritative contract for backend and infrastructure variables;
`frontend/.env.example` covers the browser-visible `VITE_*` values.

The `prod` profile fails fast at startup if it detects a development JWT
secret, a development database password or a wildcard CORS origin.

---

## Documentation

| Document                                                       | Contents                                        |
| -------------------------------------------------------------- | ----------------------------------------------- |
| [docs/architecture.md](docs/architecture.md)                     | Module boundaries, request flow, key decisions   |
| [docs/database-design.md](docs/database-design.md)               | Schema, relationships, migration strategy        |
| [docs/api-documentation.md](docs/api-documentation.md)           | REST surface, auth, error contract               |
| [docs/question-bank-guide.md](docs/question-bank-guide.md)       | Authoring, review workflow, bulk import          |
| [docs/code-execution-security.md](docs/code-execution-security.md) | Threat model and runner isolation              |
| [docs/deployment-guide.md](docs/deployment-guide.md)             | Environments, secrets, upgrade and backup        |
| [docs/troubleshooting.md](docs/troubleshooting.md)               | Common failures and how to diagnose them         |

---

## Packaging

```bash
./scripts/package-project.sh      # Linux / macOS
./scripts/package-project.ps1     # Windows PowerShell
```

Both produce `next-round-prep.zip` at the repository root, excluding
`node_modules`, build output, coverage reports and any local `.env` files.

---

## Seed data

Demo seed data is loaded when the active profile includes the `db/seed`
Flyway location (`dev` and `docker` do) **and** `NRP_SEED_DEMO_DATA=true`.
The flag is enforced in `SeedDataConfiguration`; the `prod` profile refuses to
start with it enabled.

It provides four demo accounts (administrator, hiring manager, recruiter,
candidate) and a demonstration bank: **84 approved questions**, 10 coding
challenges with public and hidden test cases, and 6 example assessment
templates. Development-only credentials and exact counts are in
[`database/seed/README.md`](database/seed/README.md).

The skills catalog itself is *not* seed data. 53 job roles, 219 skills, 265
role skill requirements, 5 experience bands and 10 behavioral rubrics are
schema migrations, because a production deployment needs them.

84 questions is a demonstration, not a bank. It is nowhere near the
1,000-question-per-category target, and the question coverage endpoint
reports live counts against targets so the gap is always visible rather than
implied away.

---

## License

[MIT](LICENSE)
