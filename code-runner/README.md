# Code Runner (isolated code execution service)

Candidate-submitted source code is untrusted input. It is executed **only**
inside a dedicated runner service that lives outside the application's
security boundary.

Nothing in this directory is required for the platform to start. When no
runner is configured, the backend returns a deterministic
`RUNNER_NOT_CONFIGURED` execution result and the coding workspace tells the
candidate that execution is unavailable. There is no in-process fallback.

---

## Why a separate service

Dockerising the main application does **not** make arbitrary code execution
safe: the application container holds database credentials, the JWT signing
key, uploaded documents and the answer key for every question. Running
candidate code there would place an attacker inside that boundary.

The runner therefore:

- runs on its own Docker network with **no route to PostgreSQL or the
  backend**;
- holds no application secrets and no database credentials;
- executes each submission in a short-lived sandbox with CPU, wall-clock,
  memory, process-count and output-size limits;
- has networking disabled inside the sandbox;
- is reached only by the backend, over an authenticated HTTP call.

See [`../docs/code-execution-security.md`](../docs/code-execution-security.md)
for the full threat model.

---

## Supported runner

The reference implementation is [Judge0](https://github.com/judge0/judge0),
self-hosted. The backend talks to it through the `CodeExecutionProvider`
interface, so an alternative runner can be dropped in by implementing that
interface — no other code changes.

---

## Enabling the runner

1. Set the runner stack's own variables in the root `.env` (they are listed
   in `.env.example` under "code-runner/docker-compose.runner.yml only"):

   ```dotenv
   RUNNER_API_PORT=2358
   JUDGE0_AUTHN_TOKEN=<a long random secret>
   RUNNER_DB_PASSWORD=<a long random secret>
   RUNNER_REDIS_PASSWORD=<a long random secret>
   ```

2. Start the runner stack:

   ```bash
   cd code-runner
   docker compose --env-file ../.env -f docker-compose.runner.yml up -d
   ```

3. Set the following in the root `.env` and restart the backend:

   ```dotenv
   NRP_RUNNER_ENABLED=true
   NRP_RUNNER_BASE_URL=http://code-runner:2358
   NRP_RUNNER_AUTH_TOKEN=<the same value as JUDGE0_AUTHN_TOKEN>
   NRP_RUNNER_TIMEOUT_SECONDS=20
   ```

4. Confirm the backend reports the runner as available:

   ```bash
   curl -fsS http://localhost:8080/actuator/health/codeRunner
   ```

---

## Configuration files

| File                                    | Purpose                                                  |
| --------------------------------------- | -------------------------------------------------------- |
| `docker-compose.runner.yml`             | Self-hosted runner stack on an isolated network           |
| `configuration/judge0.conf`             | Runner resource limits and sandbox policy                 |
| `configuration/languages.json`          | Language allowlist and per-language limits                |
| `configuration/README.md`               | How to tune limits and add a language                     |

---

## Operational limits

Defaults are intentionally conservative. They are enforced by the runner, not
by the application, so a compromised or buggy backend cannot raise them.

| Limit                 | Default |
| --------------------- | ------- |
| CPU time              | 5 s     |
| Wall-clock time       | 10 s    |
| Memory                | 256 MB  |
| Processes / threads   | 60      |
| Stack size            | 64 MB   |
| Output size           | 1 MB    |
| Network from sandbox  | disabled |
| Writable filesystem   | per-submission scratch only |
