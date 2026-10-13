# Demo seed data

Authoritative location: `backend/src/main/resources/db/seed`
(Flyway versions `V900` and above).

Seed data is loaded only when **both** conditions hold:

1. the active profile is `dev` or `docker` (these profiles add `db/seed` to
   `spring.flyway.locations`; `prod` does not), and
2. `NRP_SEED_DEMO_DATA=true`.

The `prod` profile cannot load it under any setting.

---

## Development-only credentials

> **These accounts exist for local development and demos only.** They are
> never created in a production deployment. If you enable seed data on a
> shared environment, change every password immediately.

| Role          | Email                      | Password          |
| ------------- | -------------------------- | ----------------- |
| Administrator | `admin@nextroundprep.dev`   | `DevAdmin!2026`    |
| Recruiter     | `recruiter@nextroundprep.dev` | `DevRecruiter!2026` |
| Candidate     | `candidate@nextroundprep.dev` | `DevCandidate!2026` |

Passwords are stored as BCrypt hashes; the plaintext above is documented only
so the demo is usable.

---

## What the seed contains

- The three demo accounts above, plus a demo organization.
- Job families and job roles across engineering, QA/automation, DevOps, data,
  business analysis and technical support.
- Core skills, skill categories and technologies.
- Experience bands (fresher through principal).
- Approved questions across the major categories, including MCQs with
  explanations, short-answer and scenario questions.
- Coding challenges with starter code, public test cases and hidden test
  cases.
- Behavioral questions with evaluation rubrics.
- Example assessment templates.

---

## What the seed is **not**

This is a representative sample, **not** a complete question bank. No
category reaches the 1,000-question target from seed data alone.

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
