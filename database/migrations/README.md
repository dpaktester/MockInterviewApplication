# Migration conventions

Authoritative location: `backend/src/main/resources/db/migration`.

## Version ranges

| Range           | Purpose                                              | Loaded in `prod` |
| --------------- | ---------------------------------------------------- | ---------------- |
| `V1` – `V899`   | Schema: tables, constraints, indexes, reference data  | yes              |
| `V900` and up   | Demo seed data (`db/seed`)                            | no               |

Seed data shares the Flyway version timeline so the two can never be applied
out of order, but the `db/seed` location is only added to
`spring.flyway.locations` by the `dev` and `docker` profiles. The `prod`
profile omits it, so demo accounts can never reach a deployed environment.

## Naming

```
V<version>__<snake_case_description>.sql
```

One logical change per migration. Never edit a migration that has been
applied anywhere — Flyway validates checksums and will refuse to start.
Correct a mistake with a new, higher-versioned migration.

## Portability rules

The fast test suite runs on H2 in PostgreSQL compatibility mode, and the
schema is written to work on both engines. When adding a migration:

- **No native array columns.** Use a child table for multi-valued attributes.
- **No PostgreSQL `ENUM` types.** Use `VARCHAR` plus a `CHECK` constraint and
  map it with `@Enumerated(EnumType.STRING)`.
- **No generated/computed columns.** Maintain the value in the entity's
  `@PrePersist` / `@PreUpdate` lifecycle instead. A PostgreSQL-only generated
  column would be created as a plain, permanently null column under H2.
- **JSON is stored as `TEXT`**, with the Java field suffixed `...Json`.
  Nothing queries into these payloads, so `jsonb` buys nothing and costs
  portability.
- Case-insensitive uniqueness uses a functional index
  (`CREATE UNIQUE INDEX ... ON users (lower(email))`), not `citext`.

### Partial indexes

`V4` creates a partial unique index on `questions (content_hash)` restricted
to `WHERE archived_at IS NULL`. Partial indexes are PostgreSQL-only, so this
constraint does **not** exist under H2. Duplicate detection is therefore also
implemented in the service layer; the index is defence in depth, not the only
guard.

## Current migrations

| Version | Description                                                        |
| ------- | ------------------------------------------------------------------ |
| `V1`    | Extensions, organizations, users, roles, refresh and reset tokens   |
| `V2`    | Catalog: job families, job roles, skills, technologies, experience bands |
| `V3`    | Candidate profiles and candidate skills                             |
| `V4`    | Question bank, options, tags, versions, imports, review records     |
| `V5`    | Coding challenges, languages, test cases, reference solutions       |
| `V6`    | Resumes, parsed resume skills, job descriptions                     |
| `V7`    | Assessment templates, sections, sessions, served questions, answers |
| `V8`    | Code submissions and execution results                              |
| `V9`    | Behavioral rubrics, scores, results, feedback                       |
| `V10`   | Audit events and application settings                               |

## Rollback

There are no down-migrations. To roll back, restore the pre-upgrade backup
and redeploy the previous application version. This is deliberate: automated
down-migrations routinely destroy data when a release is partially applied.
