# Deployment guide

---

## Requirements

| Component | Minimum                                     |
| --------- | ------------------------------------------- |
| Host      | 2 vCPU, 4 GB RAM, 20 GB disk                 |
| Docker    | Engine 24+ with the Compose v2 plugin        |
| Database  | PostgreSQL 16 (provided by the stack)        |
| Runner    | Separate host recommended for code execution |

Without Docker you need JDK 21, Maven 3.9+, Node 20.19+ and a reachable
PostgreSQL 16.

---

## Environments

| Overlay                   | Profile        | Seed data | PostgreSQL published | Use                      |
| ------------------------- | -------------- | --------- | -------------------- | ------------------------ |
| base only                 | `docker`       | yes       | no                   | Quick local trial         |
| `docker-compose.dev.yml`  | `docker,dev`   | yes       | yes (`5432`)         | Local development         |
| `docker-compose.prod.yml` | `docker,prod`  | **no**    | no                   | Deployed environments     |

```bash
# Development
docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d --build

# Production-oriented
docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build
```

---

## Configuration

Copy `.env.example` to `.env` and set the values. `scripts/setup.sh` /
`scripts/setup.ps1` does this and generates a strong JWT secret for you.

Required in every environment:

| Variable                   | Notes                                                    |
| -------------------------- | -------------------------------------------------------- |
| `NRP_JWT_SECRET`           | **≥ 32 characters**, high entropy. The stack refuses to start without it. |
| `NRP_DB_PASSWORD`          | Database password. Compose itself refuses to start without it — there is no default. |
| `NRP_CORS_ALLOWED_ORIGINS` | Exact origins. Required in `prod`; `*` is rejected.       |

Notable optional variables:

| Variable                             | Default     | Notes                                                                 |
| ------------------------------------ | ----------- | --------------------------------------------------------------------- |
| `NRP_SEED_DEMO_DATA`                 | `false`     | Demo accounts with published passwords. The dev overlay forces it on. |
| `NRP_FRONTEND_BIND`                  | `127.0.0.1` | Interface the frontend port binds to in the base stack.               |
| `NRP_FRONTEND_PORT`                  | `8081`      | Published frontend port.                                              |
| `NRP_RATE_LIMIT_TRUST_FORWARDED_FOR` | `false`     | Set true only behind a proxy that overwrites `X-Forwarded-For`.       |

Generate a secret:

```bash
openssl rand -base64 48
```

```powershell
[Convert]::ToBase64String((1..48 | ForEach-Object { Get-Random -Max 256 }))
```

### Production fail-fast guard

With the `prod` profile active, the application **refuses to start** if it
detects:

- the development placeholder JWT secret, or a secret shorter than 32
  characters;
- the development database password;
- a wildcard (`*`) CORS origin.

This is deliberate. A deployment that silently runs with a known signing key
is worse than one that will not start.

---

## Secrets

- `.env` is git-ignored. Never commit it.
- Prefer Docker secrets or your platform's secret manager over `.env` in a
  real deployment.
- Rotate `NRP_JWT_SECRET` on a schedule. Rotation invalidates all existing
  access tokens; users re-authenticate.
- Never pass application secrets to the code runner stack. It must not have
  them, and does not need them.

---

## Network posture

Two networks:

| Network    | Members                       | Published to host                |
| ---------- | ----------------------------- | -------------------------------- |
| `nrp-data` | backend, postgres             | nothing (dev overlay adds 5432)  |
| `nrp-edge` | backend, frontend             | frontend only                    |

PostgreSQL has **no published port** in the base or production stack, so it
is unreachable from the host and from the edge network even if the frontend
container is compromised. The development overlay publishes it for tooling;
do not use that overlay for a deployed environment.

Terminate TLS at a reverse proxy or load balancer in front of the frontend
container. The frontend image listens on `8080` as a non-root user and sets
HSTS-compatible security headers; it does not terminate TLS itself.

---

## Code runner

The runner is a **separate Compose stack** on a separate network, ideally on
a separate host. See
[`../code-runner/README.md`](../code-runner/README.md) and
[`code-execution-security.md`](code-execution-security.md).

```bash
cd code-runner
JUDGE0_AUTHN_TOKEN="$(openssl rand -hex 32)" \
  docker compose -f docker-compose.runner.yml up -d

# Let the backend reach the runner API (same host deployments)
docker network connect next-round-prep-runner_runner-api-net nrp-backend
```

Then set `NRP_RUNNER_ENABLED=true`, `NRP_RUNNER_BASE_URL` and
`NRP_RUNNER_AUTH_TOKEN` in `.env` and restart the backend.

The platform runs correctly with the runner disabled; coding challenges are
served and manually reviewed, and execution requests return
`RUNNER_NOT_CONFIGURED`.

---

## Database migrations

Flyway runs automatically at backend startup. Migrations are forward-only;
there are no down-migrations.

```bash
# Current state
docker compose exec -T postgres \
  psql -U nrp -d nextroundprep -c 'SELECT version, description, success FROM flyway_schema_history ORDER BY installed_rank DESC LIMIT 10;'
```

A failed migration leaves the application unable to start — by design. Fix
forward with a new migration, or restore the pre-upgrade backup.

---

## Health checks

| Check                | Endpoint                                   |
| -------------------- | ------------------------------------------ |
| Backend liveness     | `/actuator/health/liveness`                 |
| Backend readiness    | `/actuator/health/readiness`                |
| Frontend             | `/healthz`                                  |
| PostgreSQL           | `pg_isready` (Compose health check)         |

Compose uses `depends_on: condition: service_healthy`, so the backend does
not start before PostgreSQL accepts connections and the frontend does not
start before the backend is ready.

Point your orchestrator's liveness probe at `/actuator/health/liveness` and
its readiness probe at `/actuator/health/readiness`. Using the same endpoint
for both causes restart loops during slow migrations.

---

## Backup and restore

```bash
# Backup
docker compose exec -T postgres \
  pg_dump -U nrp -d nextroundprep --format=custom > nrp-$(date +%F).dump

# Restore
docker compose exec -T postgres \
  pg_restore -U nrp -d nextroundprep --clean --if-exists < nrp-2026-01-15.dump
```

Also back up the `backend-storage` volume, which holds uploaded résumés and
job descriptions — those are not in the database.

Back up before every upgrade.

---

## Upgrading

1. Back up the database and the storage volume.
2. Pull or build the new images.
3. `docker compose up -d --build` — Flyway applies new migrations on startup.
4. Verify `/actuator/health/readiness` returns `UP`.
5. Check `flyway_schema_history` for the expected new rows.

Roll back by restoring the backup and redeploying the previous image.

---

## Logging and monitoring

Logs go to stdout in JSON under the `prod` profile and are rotated by the
Docker json-file driver (10 MB × 5). Ship them to your log platform rather
than relying on local files.

Worth alerting on: readiness probe failures, migration failures, `5xx` rate,
authentication failure rate (credential stuffing), runner queue depth and
submission latency.

---

## Production checklist

- [ ] `NRP_JWT_SECRET` is ≥ 32 random characters, unique to this environment
- [ ] `NRP_DB_PASSWORD` is not the development default
- [ ] `NRP_CORS_ALLOWED_ORIGINS` lists exact origins, no `*`
- [ ] `NRP_SEED_DEMO_DATA=false` and no demo account exists
- [ ] `prod` profile active and the application started cleanly
- [ ] PostgreSQL publishes no host port
- [ ] TLS terminated in front of the frontend
- [ ] Code runner on a separate host, or disabled
- [ ] Automated backups scheduled and a restore rehearsed
- [ ] Health probes wired to liveness and readiness separately
- [ ] Log shipping and alerting configured
