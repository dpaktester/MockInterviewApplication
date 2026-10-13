# Database design

PostgreSQL 16 is the target engine. Flyway owns the schema; Hibernate runs
with `ddl-auto: validate` and never alters it.

Migration conventions, portability rules and the rollback policy are in
[`../database/migrations/README.md`](../database/migrations/README.md). This
document describes the model itself.

---

## Conventions

| Aspect            | Choice                                                         |
| ----------------- | --------------------------------------------------------------- |
| Primary keys      | `UUID` with `DEFAULT gen_random_uuid()` (pgcrypto)                |
| Timestamps        | `TIMESTAMPTZ`, always UTC                                         |
| Naming            | `snake_case`; tables plural, join tables `a_b`                    |
| Enumerations      | `VARCHAR` + `CHECK`, mapped `@Enumerated(EnumType.STRING)`         |
| Multi-valued data | Child tables, never array columns                                  |
| JSON payloads     | `TEXT`, Java field suffixed `...Json`                              |
| Soft delete       | `archived_at TIMESTAMPTZ NULL` where history matters               |
| Audit columns     | `created_at`, `updated_at`, `created_by_user_id`                   |

Why no `jsonb`, arrays or `ENUM` types: the fast test suite runs on H2 in
PostgreSQL compatibility mode, and keeping the DDL portable means the tests
exercise the real mappings without a container runtime. Nothing in the
application queries *into* a JSON payload, so `jsonb` would buy nothing.

---

## Migration map

| Version | Area                                                                 |
| ------- | -------------------------------------------------------------------- |
| `V1`    | Extensions, organizations, users, roles, refresh and reset tokens     |
| `V2`    | Catalog: job families, job roles, skills, technologies, experience bands |
| `V3`    | Candidate profiles and candidate skills                                |
| `V4`    | Question bank, options, tags, versions, imports, review records        |
| `V5`    | Coding challenges, languages, test cases, reference solutions          |
| `V6`    | Résumés, parsed résumé skills, job descriptions                        |
| `V7`    | Assessment templates, sections, sessions, served questions, answers    |
| `V8`    | Code submissions and execution results                                 |
| `V9`    | Behavioral rubrics, rubric scores, results, feedback                   |
| `V10`   | Audit events and application settings                                  |
| `V900+` | Demo seed data (`dev` / `docker` profiles only)                        |

---

## Identity and access (V1)

```
organizations 1---* organization_members *---1 users
users *---* roles  (via user_roles)
users 1---* refresh_tokens
users 1---* password_reset_tokens
```

- `users.email` is unique **case-insensitively**, enforced by
  `CREATE UNIQUE INDEX ... ON users (lower(email))`. `citext` would require
  an extension that H2 does not have.
- `password_hash` is BCrypt. Plaintext passwords are never stored or logged.
- `refresh_tokens` stores **only a hash** of the token. A database leak does
  not yield usable refresh tokens.
- `refresh_tokens.replaced_by_id` forms a rotation chain: using a token
  that has already been replaced indicates theft, and the whole chain is
  revoked.
- `roles.code` is constrained to `ROLE_CANDIDATE`, `ROLE_RECRUITER`,
  `ROLE_ADMIN`, `ROLE_ORG_MANAGER`.

## Catalog (V2)

Reference data that everything else hangs off: `job_families`, `job_roles`,
`skill_categories`, `skills`, `skill_aliases`, `technologies`,
`role_skill_requirements`, `experience_bands`.

- `skills.target_question_count` (default `1000`) is the per-skill coverage
  target. The coverage endpoint compares live approved counts against it, so
  the gap between sample data and the target is reported, never implied away.
- `skill_aliases` is a child table rather than an array column, which also
  makes alias lookup indexable.
- `experience_bands` use `[min_months, max_months)` — minimum inclusive,
  maximum exclusive — so adjacent bands tile without overlap or gaps.

## Candidate profiles (V3)

`candidate_profiles` records experience as **years and months**, with
`total_experience_months` as the derived value everything downstream uses.

That column is a **plain column maintained by the entity's `@PrePersist` /
`@PreUpdate`**, not a PostgreSQL generated column. A generated column would
be created as a plain, permanently-null column under H2, producing tests that
pass against a model that does not match production.

## Question bank (V4)

```
questions 1---* question_options
          1---* question_skills        *---1 skills
          1---* question_tags
          1---* question_prerequisites *---1 questions
          1---* question_versions
          1---* question_review_records
question_import_batches 1---* question_import_errors
```

- 22 `question_type` values and four difficulties (`EASY`, `MEDIUM`, `HARD`,
  `EXPERT`), both `CHECK`-constrained.
- `review_status` ∈ `DRAFT`, `PENDING_REVIEW`, `APPROVED`, `REJECTED`,
  `ARCHIVED`. Only `APPROVED` and active rows are servable.
- **Answer-key columns**: `expected_answer`, `rubric_json`, and
  `question_options.is_correct`. Candidate-facing queries exclude them in
  SQL.
- **Deduplication**: `normalized_text` (case-folded, whitespace-collapsed,
  punctuation-normalised) and `content_hash` (SHA-256 of the normalised text
  plus the primary skill). A partial unique index
  `WHERE archived_at IS NULL` enforces it in PostgreSQL. Partial indexes do
  not exist in H2, so the service layer performs the same check — the index
  is defence in depth, not the sole guard.
- `question_versions` keeps the full prior content of every edit, so a
  question's history is reconstructible.
- `ai_generated` flags rows that must pass human review regardless of author.

### Authoring rule in the schema

`author_user_id` plus `review_status` encode the rule that candidates and
administrators may author questions while recruiters may not. The constraint
is enforced in the service layer (role check on create, and forcing
`PENDING_REVIEW` for candidate authors) because it depends on the actor's
role, which is not a column of `questions`.

## Coding challenges (V5)

```
coding_challenges 1---1 questions
                  1---* coding_challenge_languages
                  1---* coding_test_cases      (visibility PUBLIC | HIDDEN)
                  1---* reference_solutions     -- answer key
```

`coding_test_cases.visibility` is the candidate-facing boundary. Queries
serving candidates filter `visibility = 'PUBLIC'` in SQL;
`reference_solutions` are never loaded into a candidate-facing object graph.

## Documents (V6)

`resumes`, `parsed_resume_skills`, `job_descriptions`,
`job_description_skills`. Uploaded files are stored outside the database;
the tables hold metadata, extracted text and the skills matched back to the
catalog, which feeds résumé- and JD-based question selection.

## Assessments (V7)

```
assessment_templates 1---* assessment_sections
assessment_sessions  1---* assessment_session_sections
                     1---* assessment_questions  -- snapshot of what was served
assessment_questions 1---* candidate_answers
candidate_answers    1---* candidate_answer_options
```

`assessment_questions` **snapshots** the question text, options and scoring
metadata as served. Editing or archiving a question later cannot retroactively
change a completed assessment, so a past result stays reproducible and
defensible.

`candidate_answer_options` is a child table rather than an array, which keeps
multi-select answers queryable and portable.

## Code submissions (V8)

`code_submissions` (`RUN` for candidate-triggered trial runs, `SUBMIT` for
graded attempts) and `code_execution_results`, one row per test case
executed. Each result mirrors the test case's visibility, so a candidate can
be shown pass/fail for a hidden case without ever receiving its input or
expected output.

## Behavioral and results (V9)

`behavioral_rubrics`, `question_behavioral_rubrics`,
`behavioral_rubric_scores`, `assessment_results`, `skill_scores`,
`topic_scores`, `difficulty_scores`, `candidate_feedback`,
`interview_feedback`.

`assessment_results.calculation_breakdown_json` records the inputs, weights
and intermediate values of every score. A score is always reconstructible —
never a number the candidate must take on trust.

## Platform (V10)

`audit_events` is append-only: actor, action, entity type and id, timestamp,
IP, user agent and a detail payload. `application_settings` holds runtime
configuration that administrators may change without a redeploy.

---

## Indexing

Beyond primary and foreign keys:

- `users (lower(email))` — unique, case-insensitive login lookup.
- `questions (primary_skill_id, difficulty, review_status, active)` — the
  hot path for the question selection engine.
- `questions (content_hash) WHERE archived_at IS NULL` — unique, dedup.
- `questions (min_experience_months, max_experience_months)` — experience
  range matching.
- `assessment_sessions (candidate_user_id, status, created_at DESC)` —
  candidate dashboard.
- `audit_events (occurred_at DESC)` and `(actor_user_id, occurred_at DESC)` —
  audit viewer.
- `refresh_tokens (token_hash)` — unique, rotation lookup.

---

## Referential integrity

`ON DELETE` is chosen per relationship rather than uniformly:

| Behaviour     | Used for                                                      |
| ------------- | -------------------------------------------------------------- |
| `CASCADE`     | Owned children (options, tags, answers, execution results)      |
| `RESTRICT`    | Catalog references that would orphan content (`questions.primary_skill_id`) |
| `SET NULL`    | Attribution that may outlive the referent (`author_user_id`, `approved_by_user_id`) |

Deleting a user must not delete the assessment history that references them,
so attribution columns null out rather than cascade.
