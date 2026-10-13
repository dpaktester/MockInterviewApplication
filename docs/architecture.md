# Architecture

## Overview

Next Round Prep is a **modular monolith**: one Spring Boot deployable
partitioned into feature modules with enforced boundaries, plus a separate
React single-page application and a deliberately isolated code execution
service.

A monolith is the right shape here because every feature shares one
transactional data model — a question, the assessment that served it, the
answer and the resulting score are a single consistency domain. Splitting
that across services would buy distribution problems and no isolation
benefit. The one thing that genuinely *must* be isolated — running untrusted
candidate code — is isolated, as its own service outside the application's
security boundary.

```mermaid
flowchart LR
    Browser["Browser (React SPA)"]
    Nginx["nginx<br/>static assets + /api proxy"]
    Backend["Spring Boot API<br/>(modular monolith)"]
    DB[("PostgreSQL 16")]
    Runner["Code runner<br/>(isolated, separate stack)"]

    Browser --> Nginx
    Nginx -->|/api| Backend
    Backend --> DB
    Backend -->|authenticated HTTP| Runner

    style Runner stroke-dasharray: 5 5
```

The dashed boundary is the important one: the runner has **no** route to
PostgreSQL, holds no application secret, and is reachable only from the
backend.

---

## Backend module map

Package root `com.nextroundprep`.

| Module         | Responsibility                                                         |
| -------------- | ---------------------------------------------------------------------- |
| `config`       | `@ConfigurationProperties` binding, the production fail-fast guard      |
| `common`       | Error contract, pagination, auditing, shared utilities                  |
| `security`     | JWT issue/verify, refresh-token rotation, filter chain, authorization    |
| `user`         | Accounts, roles, registration, password reset                           |
| `organization` | Organizations and membership                                            |
| `catalog`      | Job families, job roles, skills, technologies, experience bands         |
| `candidate`    | Candidate profiles and declared skills                                  |
| `question`     | Question bank: authoring, review workflow, search, bulk import, coverage |
| `coding`       | Coding challenges, test cases, submissions, execution provider          |
| `document`     | Résumé and job-description upload, parsing, skill extraction            |
| `assessment`   | Interview configuration, question selection, session lifecycle, answers  |
| `behavioral`   | Rubrics and rubric scoring                                              |
| `scoring`      | Score calculation and the explainable breakdown                         |
| `audit`        | Immutable audit event log                                               |
| `settings`     | Runtime application settings                                            |
| `ai`           | Optional AI assistance behind a feature flag; disabled by default        |

### Boundary rule

A module may call another module's **service**. It may never call another
module's **repository** or entity internals. This keeps invariants (for
example "candidate-authored questions are forced to `PENDING_REVIEW`") in one
enforceable place instead of scattered across callers.

### Layering within a module

```
controller  ->  service  ->  repository  ->  entity
     |             |
    DTO        domain logic, transactions, authorization
```

Entities never cross the controller boundary. Every response is a DTO, which
is also the mechanism that keeps answer-key fields off the wire.

---

## Request flow

1. nginx serves the SPA and proxies `/api` to the backend, so the browser
   sees one origin and the default deployment needs no CORS.
2. `JwtAuthFilter` validates the bearer token and populates the security
   context. Stateless — no server-side session.
3. Method-level authorization (`@PreAuthorize`) enforces the role matrix.
   Ownership checks ("is this *your* assessment session?") live in services,
   because role alone is never sufficient.
4. The service runs the use case in a transaction and returns a DTO.
5. `GlobalExceptionHandler` maps exceptions to the single error contract.

---

## Key design decisions

### Answer-key protection is a query concern, not a mapping concern

`questions.expected_answer`, `questions.rubric_json`,
`question_options.is_correct`, hidden `coding_test_cases` and all
`reference_solutions` are answer-key material.

Candidate-facing repository methods filter these **in SQL**, not in Java. A
projection mistake in a DTO mapper is a plausible bug; if the data never
leaves the database, that bug cannot leak the answer key.

### Scoring is server-side and explainable

The client never computes or submits a score. The scoring service persists a
`calculation_breakdown_json` alongside every result recording the inputs,
weights and intermediate values, so any score can be reconstructed and
defended rather than taken on trust.

### Questions are snapshot-served

`assessment_questions` stores a snapshot of the question as served. Editing
or archiving a question later never retroactively changes a completed
assessment — a past result stays reproducible.

### Experience matching uses months

Candidates record years *and* months. Everything downstream works in total
months, with question ranges as `[min, max)`. "Exactly 2.5 years" is a real
distinction from "2 years" when selecting questions, and rounding to years
throws it away.

### The schema is deliberately portable

No native arrays, no PostgreSQL `ENUM` types, no generated columns, JSON
stored as `TEXT`. This lets the fast test suite run on H2 in PostgreSQL mode
with no Docker daemon, while PostgreSQL remains the real target. The
constraints this imposes are mild; the payoff is a test suite that runs
everywhere in seconds. See
[`../database/migrations/README.md`](../database/migrations/README.md).

The one PostgreSQL-only construct — the partial unique index for question
deduplication — is backed by an application-level check, so correctness does
not depend on the engine.

### Code execution is a provider, not a feature

`CodeExecutionProvider` is an interface. The real implementation calls the
isolated runner over HTTP. When no runner is configured, a disabled
implementation returns a deterministic `RUNNER_NOT_CONFIGURED` result. There
is no in-process fallback, because the safe-looking fallback ("just run it in
a thread with a timeout") is exactly the vulnerability. See
[`code-execution-security.md`](code-execution-security.md).

### AI is optional and off

AI-assisted question generation and answer evaluation sit behind
`NRP_AI_ENABLED`, default `false`. The platform is fully functional without
it, and AI-generated questions are flagged and routed through human review.

---

## Frontend architecture

| Concern          | Approach                                                   |
| ---------------- | ---------------------------------------------------------- |
| Routing          | `react-router-dom`, route-level code splitting              |
| Server state     | TanStack Query — caching, retry and invalidation            |
| Client state     | React context for auth and theme; local state elsewhere     |
| Forms            | `react-hook-form` + `zod`, schemas shared with API types    |
| Editor           | Monaco, lazily loaded in its own chunk                      |
| Charts           | Recharts, lazily loaded                                     |
| Styling          | Hand-rolled CSS design system with custom properties        |

No global state library: server state belongs in the query cache, and the
genuinely global client state is two values. Monaco and Recharts are the two
heavy dependencies and are both split out of the main bundle.

Access tokens are short-lived and held in memory; refresh tokens are rotated
on each use so a stolen refresh token is detectable.

---

## Deployment topology

Two Docker networks. `nrp-data` carries backend↔PostgreSQL traffic;
`nrp-edge` carries browser-facing traffic. PostgreSQL joins only `nrp-data`
and publishes no host port outside the development overlay, so the database
is unreachable from the edge even if the frontend container is compromised.

The code runner is a **separate Compose stack** on its own internal network,
joined to the backend by a single API network. See
[`deployment-guide.md`](deployment-guide.md).
