# Database

PostgreSQL 16 is the target database. Schema changes are applied exclusively
by Flyway at application startup; Hibernate runs with `ddl-auto: validate` and
never alters the schema.

## Where the SQL actually lives

| Content            | Location                                         |
| ------------------ | ------------------------------------------------ |
| Schema migrations  | `backend/src/main/resources/db/migration`         |
| Demo seed data     | `backend/src/main/resources/db/seed`               |

The reference project layout places these under `database/`. They live on the
backend classpath instead, because Flyway must be able to read them from
inside the packaged jar and the running container. Keeping one authoritative
copy avoids the classic failure mode where a migration is edited in one tree
and silently not applied from the other.

This directory holds the documentation and operational notes for that schema:

| File                     | Contents                                        |
| ------------------------ | ----------------------------------------------- |
| `migrations/README.md`   | Migration conventions, ordering and rollback     |
| `seed/README.md`         | What the demo seed contains and its credentials  |

The full schema reference — tables, relationships and design rationale — is
in [`../docs/database-design.md`](../docs/database-design.md).

## Applying migrations

Migrations run automatically when the backend starts with the `dev`, `docker`
or `prod` profile. To run them without starting the application:

```bash
cd backend
mvn flyway:migrate \
  -Dflyway.url=jdbc:postgresql://localhost:5432/nextroundprep \
  -Dflyway.user=nrp \
  -Dflyway.password=***
```

## Backups

```bash
docker compose exec -T postgres \
  pg_dump -U nrp -d nextroundprep --format=custom > nrp-backup.dump

docker compose exec -T postgres \
  pg_restore -U nrp -d nextroundprep --clean --if-exists < nrp-backup.dump
```

Back up before every upgrade. Flyway migrations are forward-only.
