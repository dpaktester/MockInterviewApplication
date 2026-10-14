# Demo seed data

Authoritative location: `backend/src/main/resources/db/seed`
(Flyway versions `V900` and above).

Seed data is loaded only when **both** conditions hold:

1. the active profile adds `db/seed` to `spring.flyway.locations` (`dev` and
   `docker` do; `prod` does not), and
2. `NRP_SEED_DEMO_DATA=true`.

The second condition is enforced in `SeedDataConfiguration`, which removes the
seed location from the Flyway configuration when the flag is false. The `prod`
profile cannot load seed data under any setting, and `ProductionConfigGuard`
refuses to start at all if the flag is true there.

Turning the flag off later does not remove demo data that has already been
applied — Flyway has recorded those migrations as run. Removing seeded data
from an existing database is a restore, not a configuration change.

---

## Development-only credentials

> **These accounts exist for local development and demos only.** They are
> never created in a production deployment. If you enable seed data on a
> shared environment, change every password immediately.

| Role          | Email                      | Password          |
| ------------- | -------------------------- | ----------------- |
| Administrator | `admin@nextroundprep.dev`   | `DevAdmin!2026`    |
| Hiring manager | `manager@nextroundprep.dev` | `DevManager!2026` |
| Recruiter     | `recruiter@nextroundprep.dev` | `DevRecruiter!2026` |
| Candidate     | `candidate@nextroundprep.dev` | `DevCandidate!2026` |

Passwords are stored as BCrypt hashes; the plaintext above is documented only
so the demo is usable. The administrator deliberately has no organization, so
the platform-wide and organization-scoped views can both be exercised.

---

## What the seed contains

Four files, each verified against a real PostgreSQL 16 instance by
`FlywayMigrationTest`:

| File | Contents |
| ---- | -------- |
| `V900__demo_accounts.sql` | A demo organization, the four accounts above with one role each, and a candidate profile with 63 months of experience. |
| `V901__sample_questions.sql` | 74 approved questions with 76 MCQ options, 22 behavioral rubric links and a `sample-bank` tag. |
| `V902__sample_coding_challenges.sql` | 10 coding challenges, 17 language variants with starter code, 50 test cases (19 public, 31 hidden) and 10 reference solutions. |
| `V903__sample_assessment_templates.sql` | 6 assessment templates with 17 sections, covering backend, automation, frontend, DBA, business analysis and application support. |

**The skills catalog is not seed data.** Job families, job roles, skill
categories, skills, aliases, technologies, role skill requirements,
experience bands and behavioral rubrics are schema migrations
(`V14__catalog_reference_data.sql` and `V15__behavioral_rubrics.sql`) because
production needs them. They are present whether or not demo data is enabled:
7 job families, 53 job roles, 11 skill categories, 219 skills, 35 aliases,
20 technologies, 265 role skill requirements, 5 experience bands and 10
behavioral rubrics.

---

## What the seed is **not**

84 sample questions is a demonstration, **not** a question bank. No category
comes close to the 1,000-question target from seed data alone, and nothing in
the product pretends otherwise.

Actual coverage is always visible rather than assumed: the question coverage
endpoint reports live counts per skill against the configured
`target_question_count`, so the gap between sample data and the target is
reported by the platform itself. Use the bulk import tooling in
[`../../question-bank/README.md`](../../question-bank/README.md) to grow the
bank.

---

## Resetting

```bash
docker compose down -v        # drops the postgres-data volume
docker compose up -d --build  # re-runs every migration including the seed
```
