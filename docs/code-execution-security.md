# Code execution security

Candidate-submitted source code is **untrusted, attacker-controlled input
that the platform is explicitly asked to execute**. It is treated as such.

> Dockerising the main application does not make arbitrary code execution
> safe. The application container holds the database credentials, the JWT
> signing key, uploaded résumés and the answer key for every question in the
> bank. Running candidate code there hands all of it to the candidate.

---

## Threat model

An attacker is an authenticated candidate — a legitimate user — who can
submit arbitrary source code in any allowed language and control its stdin.

| Threat                                              | Control                                                          |
| --------------------------------------------------- | ---------------------------------------------------------------- |
| Read the answer key or hidden test cases             | Runner has no database route and no application credentials; hidden cases are filtered in SQL before they leave the DB |
| Steal the JWT signing key or DB password             | Runner holds no application secret; secrets are never passed to a submission |
| Exfiltrate data over the network                     | Sandbox networking disabled (`ENABLE_NETWORK=false`, `ALLOW_ENABLE_NETWORK=false`) |
| Exhaust CPU (infinite loop, fork bomb)               | CPU-time, wall-clock and process-count limits enforced by the runner |
| Exhaust memory                                       | Per-submission memory and stack limits                            |
| Exhaust disk (write a huge file, flood stdout)       | File-size and output-size caps; scratch filesystem per submission  |
| Escape the sandbox into the host                     | Isolation is the runner's job, and the runner runs on its own stack with no route to application data |
| Persist across submissions                           | Each submission gets a fresh, discarded sandbox                    |
| Denial of service by submission flooding             | Bounded runner queue; per-user rate limiting in the backend        |
| Reach internal services (SSRF from inside the sandbox) | Runner's worker network is `internal: true` — no outbound route   |

---

## Isolation boundaries

```mermaid
flowchart TB
    subgraph app["Application stack - trusted"]
        Backend["Spring Boot API<br/>DB credentials, JWT key, answer key"]
        DB[("PostgreSQL")]
        Backend --- DB
    end

    subgraph runner["Runner stack - untrusted execution"]
        API["Runner API"]
        Worker["Sandbox workers<br/>candidate code runs here"]
        API --- Worker
    end

    Backend -->|"authenticated HTTP, API port only"| API
    Worker -.->|"no route"| DB
```

Concretely:

- The runner stack is a **separate Compose project** with its own networks,
  database and volumes (`code-runner/docker-compose.runner.yml`).
- The worker network is declared `internal: true`: no outbound route at all.
- The only connection between the stacks is the backend calling the runner's
  API port with a shared auth token.
- The runner's own PostgreSQL holds submission bookkeeping only. It is not
  the application database and shares no credential with it.

---

## What never happens

- Candidate code is **never** executed in the Spring Boot JVM — no
  `ScriptEngine`, no `Runtime.exec`, no dynamic classloading of submissions.
- Candidate code is **never** executed in the frontend container or in the
  PostgreSQL container.
- There is **no** in-process fallback when the runner is unavailable. The
  backend returns a deterministic `RUNNER_NOT_CONFIGURED` result and the UI
  says execution is unavailable. A convenience fallback here would silently
  undo every control on this page.
- Candidate code **never** receives an environment variable, mounted secret
  or database connection string.

---

## Enforced limits

Defaults from `code-runner/configuration/judge0.conf`:

| Limit                | Default  | Ceiling  |
| -------------------- | -------- | -------- |
| CPU time             | 5 s      | 10 s     |
| Wall-clock time      | 10 s     | 20 s     |
| Memory               | 256 MB   | 512 MB   |
| Stack                | 64 MB    | 128 MB   |
| Processes / threads  | 60       | 120      |
| File size            | 4 MB     | 8 MB     |
| Captured output      | 1 MB     | —        |
| Network              | disabled | disabled |

These are enforced by the runner, outside the application's control, so a
compromised or buggy backend cannot raise them.

The backend sends an effective CPU limit of
`min(ceil(challenge.timeLimitMs / 1000), nrp.runner.cpu-time-limit-seconds)`.
Configuration always wins, so a challenge author cannot buy a submission more
CPU than the operator permits.

---

## Backend-side controls

Even with the runner isolated, the backend applies its own limits — the
runner is a second line of defence, not the only one.

- **Language allowlist.** A language must pass all three checks before any
  outbound call: enabled for the specific challenge, present in the server
  allowlist `nrp.runner.allowed-languages`, *and* supported by the configured
  runner. Failing any one returns `400 VALIDATION_ERROR`.
- **Source size cap.** Submissions over `nrp.runner.max-source-length`
  (default 64 000 characters) are rejected with `413 PAYLOAD_TOO_LARGE`
  before anything is persisted.
- **Fail-closed provider selection.** `CodeRunnerConfiguration` only yields a
  real runner for `nrp.runner.enabled=true` *and* a provider name it
  recognises. Anything else — including a typo in the provider name — binds
  the `DisabledCodeRunner`, which refuses every request. There is no code
  path that degrades to in-process execution.
- **Concurrency gate.** A fair semaphore bounded by
  `nrp.runner.max-concurrent` limits in-flight executions, with a 30 s
  acquisition timeout, so a submission flood queues rather than exhausting
  the backend's request threads.
- **Correctness decided in-process.** The expected output is never sent to
  the provider; the backend's own comparator decides pass/fail. A
  compromised runner can lie about stdout, but it cannot mark a wrong answer
  correct.
- **Rate limiting.** Run and submit actions are rate-limited per user and per
  session.
- **Request timeout.** Calls to the runner have a hard client-side timeout so
  a hung runner cannot exhaust the backend's threads.
- **Output truncation.** Captured stdout/stderr is truncated to 20 000
  characters before storage and again before display.
- **Hidden test cases filtered in SQL.** Candidate-facing queries select
  `WHERE visibility = 'PUBLIC'`. Hidden cases and reference solutions never
  enter a candidate-facing object graph at all, so no mapping mistake can
  expose them. For hidden cases a candidate receives only the aggregate
  `hiddenTestCount` / `hiddenTestsPassed` counters — never a per-case row,
  input, or expected output.
- **Audit trail.** Every run and submit is recorded with the actor, session,
  challenge, language and outcome. A mid-flight runner failure is persisted
  as `RUNNER_UNAVAILABLE` rather than discarded, so the history has no gaps.

---

## Operating without a runner

The platform starts and runs correctly with `NRP_RUNNER_ENABLED=false`
(the default). Coding challenges are still authored, served and manually
reviewed; only automated execution is unavailable, and the UI states that
plainly rather than failing opaquely.

This is the correct default: a platform that silently executes untrusted code
somewhere convenient is worse than one that declines to execute it.

---

## Operational guidance

1. Run the runner stack on a **separate host or VM** in any environment that
   matters. Container isolation is good; it is not a hypervisor.
2. Never set `ENABLE_NETWORK=true`.
3. Rotate `JUDGE0_AUTHN_TOKEN` / `NRP_RUNNER_AUTH_TOKEN` on the same schedule
   as other secrets.
4. Monitor runner queue depth and submission latency. A sustained spike is
   usually an abuse attempt, not organic load.
5. Keep the runner image patched; sandbox escapes are patched upstream.
6. Do not expose the runner API to the internet. It is bound to loopback and
   the backend's network by default — keep it that way.
