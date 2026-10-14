# End-to-end tests

Playwright tests that drive a **running** Next Round Prep stack through a
real browser. They are the slowest and most realistic layer of the test
pyramid; unit and slice tests live in `backend/src/test` and `frontend/src`.

## Prerequisites

The stack must already be running — these tests do not start it:

```bash
docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d --build
```

Wait for the backend to report readiness:

```bash
curl -fsS http://localhost:8080/actuator/health/readiness
```

## Running

```bash
cd e2e
npm install
npm run install-browsers   # one-time: downloads Chromium
npm test
```

| Command                  | Effect                                   |
| ------------------------ | ---------------------------------------- |
| `npm test`               | Headless run, list + HTML reporter        |
| `npm run test:headed`    | Watch the browser                         |
| `npm run test:ui`        | Interactive Playwright UI mode            |
| `npm run report`         | Open the last HTML report                 |

Traces, screenshots and video are retained on failure only.

## Targeting another environment

```bash
E2E_BASE_URL=https://staging.example.com \
E2E_API_BASE_URL=https://api.staging.example.com \
npm test
```

## Test data

Tests sign in with the demo accounts created by the seed data, so the stack
must be running with `NRP_SEED_DEMO_DATA=true` (the default for the `dev` and
`docker` profiles). Credentials are documented in
[`../database/seed/README.md`](../database/seed/README.md).

Tests must create whatever they mutate and must not depend on state left
behind by an earlier test — `fullyParallel` is off, but ordering is still not
a contract.

## Coverage

| Spec file                  | Covers                                                        |
| -------------------------- | ------------------------------------------------------------- |
| `smoke.spec.ts`            | Stack is up: SPA served, SPA fallback, health endpoints, unauthenticated access rejected |
| `auth.spec.ts`             | Registration (including password mismatch), login, bad password, sign-out |
| `interview.spec.ts`        | Candidate onboarding, interview configuration wizard, objective assessment, submission, result dashboard, progress history |
| `admin-questions.spec.ts`  | Question bank browsing and filters, review queue, reject-needs-a-reason, dry-run import, candidate-authored question starts as `DRAFT` |
| `authorization.spec.ts`    | Anonymous redirect, candidate and recruiter blocked from `/admin`, recruiter cannot author or import questions (UI and API), tampered/missing tokens, foreign session masked as 404 |

The coding-IDE test in `interview.spec.ts` is skipped unless the isolated
runner is up; enable it with `E2E_RUNNER_ENABLED=1` once
`code-runner/docker-compose.runner.yml` is running, because Run/Submit
otherwise returns "execution runner not configured" by design.

`npm run typecheck` compiles the specs without a running stack, which is the
only check that can be made when Docker is unavailable.
