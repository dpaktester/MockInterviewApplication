# Troubleshooting

---

## Build and tooling

### `mvn` builds with the wrong Java version

```
error: invalid target release: 21
```

Maven uses `JAVA_HOME`, not whatever `java` resolves to on `PATH`.

```bash
java -version          # what PATH gives you
mvn -version           # what Maven will actually use
```

```powershell
# Windows: set it for the current shell before running Maven
$env:JAVA_HOME = 'C:\Path\To\jdk-21'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
mvn -version
```

Environment variables set in one shell do not persist to the next.

### `mvn -o` fails with "has not been downloaded from it before"

Offline mode cannot resolve an artifact that is not already in `~/.m2`.
`dependency:go-offline` does not always fetch every plugin dependency. Run
once online:

```bash
mvn -B compile
```

### `npm run build` fails with TypeScript errors only in CI

The build runs `tsc -b` before Vite. `npm run dev` does **not** type-check —
it strips types. Run `npm run typecheck` locally before pushing.

### Vitest: "Failed to load url .../setup.ts. Does the file exist?"

The file exists, but the checkout is behind a junction, mount or symlink
whose resolved real path Vite cannot round-trip through module URLs (paths
containing `{`, `}` or `#` are the usual culprits).

`vite.config.ts` sets `resolve.preserveSymlinks: true` to avoid resolving
into the real path. If you hit this elsewhere, move the checkout to a plain
path such as `C:\dev\next-round-prep`.

---

## Docker

### `error during connect: ... //./pipe/docker_engine`

The Docker daemon is not running. Start Docker Desktop or Rancher Desktop
and wait for it to report ready, then:

```bash
docker info
```

### `NRP_JWT_SECRET must be set`

Compose refuses to start the backend without it. Create `.env`:

```bash
cp .env.example .env
./scripts/setup.sh     # or setup.ps1 -- generates a secret for you
```

### Port already in use

```
Bind for 0.0.0.0:8081 failed: port is already allocated
```

Change the published port in `.env` (`NRP_FRONTEND_PORT`,
`NRP_BACKEND_PORT`, `NRP_DB_PORT_HOST`) or stop the process using it.

### Backend container restarts repeatedly

```bash
docker compose logs --tail=100 backend
```

Most common causes, in order: a failed Flyway migration, an unreachable
database, and the `prod` configuration guard rejecting a weak secret. All
three print an explicit reason.

### Frontend shows a blank page

Check the browser console. If it reports a blocked script, the CSP in
`frontend/nginx.conf` is rejecting something the build emitted — fix the
build or extend the policy deliberately, don't disable it. If `/api` calls
404, the backend container is not healthy; nginx proxies to `backend:8080`.

---

## Database

### Flyway: "Validate failed: migration checksum mismatch"

An already-applied migration was edited. Never edit an applied migration.

- Local throwaway database: `docker compose down -v && docker compose up -d`.
- Anywhere else: revert the edit and add a **new** migration.

### Flyway: "Found non-empty schema without schema history table"

The database has tables but no `flyway_schema_history` — usually a schema
created by Hibernate `ddl-auto` or a manual script. Start from a clean
database, or baseline deliberately after verifying the existing schema
matches `V1`.

### Hibernate: "Schema-validation: missing table / wrong column type"

The entity mapping and the migrations have drifted. The migrations are
authoritative — fix the entity, or add a migration. Do **not** switch
`ddl-auto` to `update`; that silently diverges production from the
migrations.

### `relation "..." does not exist` in a test only

The fast test suite runs on H2 with Hibernate-generated DDL, not Flyway. If
something works in PostgreSQL but not H2, you have probably used a
PostgreSQL-only construct. See the portability rules in
[`../database/migrations/README.md`](../database/migrations/README.md).

---

## Authentication

### Every request returns `401`

- The access token expired (15 minutes by default). Call
  `POST /api/v1/auth/refresh`.
- The header must be exactly `Authorization: Bearer <token>`.
- `NRP_JWT_SECRET` changed. Rotating it invalidates every existing token;
  users must re-authenticate.

### Refresh suddenly fails and the user is logged out everywhere

Refresh tokens rotate on every use. Presenting an already-rotated token is
treated as theft and revokes the whole chain. This usually means two clients
(or two browser tabs with a race) tried to refresh with the same token.

### `403` where you expect success

Check the role matrix in
[`api-documentation.md`](api-documentation.md#role-matrix). The most common
surprise is intentional: **the recruiter/interviewer role cannot author or
import questions.**

### `404` on a resource you believe exists

Authorization failures on resources you do not own return `404`, not `403`,
so the API does not confirm the resource exists. Check ownership.

---

## Code execution

### Running code returns `RUNNER_NOT_CONFIGURED`

Expected when no runner is configured — the default. There is deliberately
no in-process fallback. To enable execution, follow
[`../code-runner/README.md`](../code-runner/README.md).

### Submissions time out

The default CPU limit is 5 s and the wall-clock limit 10 s. Either the
solution is genuinely too slow, or the challenge's limits are unrealistic
for the language — compiled and JVM languages need more headroom than
interpreted ones (`limits` per language in
`code-runner/configuration/languages.json`).

### A submission tries to reach the network and fails

Correct and non-negotiable. Sandbox networking is disabled. Do not author
challenges that require network access.

### Language rejected with "unsupported language"

A language must be in `code-runner/configuration/languages.json` **and**
allowed for that specific challenge. Both are checked.

---

## Tests

### Backend integration tests fail to start

They use Testcontainers and need a running Docker daemon. They are tagged
`integration` and excluded from `mvn test`; run them explicitly:

```bash
mvn verify -Pintegration-tests
```

With no daemon available, run the fast suite (`mvn test`) and report the
integration tests as skipped — never as passed.

### Playwright tests fail immediately

They run against an already-running stack; they do not start one.

```bash
docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d --build
curl -fsS http://localhost:8080/actuator/health/readiness
cd e2e && npm run install-browsers && npm test
```

They also need demo seed data (`NRP_SEED_DEMO_DATA=true`).

---

## Diagnostics

```bash
docker compose ps                                  # container state and health
docker compose logs -f backend                     # follow backend logs
docker compose exec postgres psql -U nrp -d nextroundprep
curl -fsS http://localhost:8080/actuator/health | jq
```

Every `5xx` response carries a `traceId`. Grep the backend log for it to get
the full context of that specific failure.
