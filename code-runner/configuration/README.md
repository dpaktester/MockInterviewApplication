# Runner configuration

| File              | Purpose                                                        |
| ----------------- | -------------------------------------------------------------- |
| `judge0.conf`     | Sandbox resource limits and submission policy for the runner    |
| `languages.json`  | Language allowlist, runner language IDs, per-language limits and editor starter templates |

## Tuning limits

Edit `judge0.conf` and restart the runner stack:

```bash
cd code-runner
docker compose -f docker-compose.runner.yml up -d --force-recreate
```

Two rules when changing limits:

1. Never set `ENABLE_NETWORK` or `ALLOW_ENABLE_NETWORK` to `true`. Network
   access from a sandbox allows data exfiltration and arbitrary dependency
   downloads, and defeats the isolation this service exists to provide.
2. Keep every `MAX_*` ceiling close to its default. The ceiling is what a
   submission can actually request, not what it gets by default.

## Adding a language

1. Confirm the runner image supports it and note its numeric language ID
   (`GET /languages` on the runner API).
2. Add an entry to `languages.json` with `key`, `displayName`,
   `runnerLanguageId`, `monacoLanguage`, `fileExtension` and a
   `starterTemplate`. Add a `limits` override only if the default CPU/memory
   budget is genuinely too small — compiled and JVM languages usually need
   more than interpreted ones.
3. Add the matching value to the `coding_challenge_languages.language` check
   constraint via a new Flyway migration, so the database and the allowlist
   cannot drift.
4. Restart the backend. The allowlist is read at startup and enforced before
   any request reaches the runner.

A language absent from `languages.json` is rejected by the backend, so the
allowlist is enforced on both sides of the boundary.
