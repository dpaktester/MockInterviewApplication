# Question bank guide

How questions are authored, reviewed, imported and kept honest.

---

## Who may add questions

| Role                    | Author | Import | Approve |
| ----------------------- | ------ | ------ | ------- |
| Administrator           | yes    | yes    | yes     |
| Candidate               | yes    | yes    | no      |
| Recruiter / Interviewer | **no** | **no** | no      |

Candidates may contribute questions; their submissions always enter the
review workflow and are never servable until an administrator approves them.
The recruiter/interviewer role is excluded from authoring entirely — a person
who evaluates candidates should not also be writing the questions they are
evaluated on.

This is enforced in the service layer. The API rejects a recruiter's authoring
attempt with `403` regardless of what the client sends, and forces
`PENDING_REVIEW` on candidate-authored questions regardless of the submitted
`reviewStatus`.

---

## Review workflow

```mermaid
stateDiagram-v2
    [*] --> DRAFT: admin creates
    [*] --> PENDING_REVIEW: candidate creates
    DRAFT --> PENDING_REVIEW: submit for review
    PENDING_REVIEW --> APPROVED: admin approves
    PENDING_REVIEW --> REJECTED: admin rejects (reason required)
    REJECTED --> PENDING_REVIEW: author revises and resubmits
    APPROVED --> ARCHIVED: admin archives
    ARCHIVED --> APPROVED: admin restores
```

Only `APPROVED` **and** `active` **and** not-archived questions are visible
to the selection engine. Every transition writes a `question_review_records`
row with the actor, timestamp and reason, so the provenance of any question
is reconstructible.

Questions flagged `aiGenerated` always require human review, whoever authored
them.

---

## Anatomy of a good question

| Field                   | Guidance                                                              |
| ----------------------- | --------------------------------------------------------------------- |
| `questionText`          | Self-contained. A candidate should not need the option list to know what is being asked. |
| `questionType`          | Pick the narrowest type that fits; it drives the answer UI and scoring. |
| `primarySkill`          | One skill. Use `additionalSkills` for secondary coverage.               |
| `topic` / `subtopic`    | Drives the topic-level score breakdown. Be consistent — these group results. |
| `difficulty`            | Relative to the experience range, not absolutely. "Hard for a fresher" is `EASY`/`MEDIUM` with a low experience range, not `HARD`. |
| `minExperienceMonths` / `maxExperienceMonths` | `[min, max)`. Leave `max` blank for "no upper bound". |
| `estimatedTimeSeconds`  | Honest estimate; the assessment time budget is built from these.        |
| `explanation`           | Always write one. It is the candidate's post-assessment learning.       |
| `expectedAnswer`        | Answer-key material. Required for short-answer scoring and reviewer guidance. |

### Writing MCQ distractors

A distractor should be wrong for a *reason a real candidate would believe*.
Options that are obviously absurd test nothing and inflate scores. Avoid
"all of the above" and "none of the above": they test exam technique rather
than knowledge.

- `MCQ_SINGLE` and `TRUE_FALSE`: exactly one correct option.
- `MCQ_MULTI`: at least one correct option, at least two options, and
  partial credit applies — so every option must be defensible either way.

### Coding challenges

- State input and output format explicitly, with a worked example.
- State constraints. A candidate cannot choose an algorithm without them.
- Provide at least two **public** test cases so a candidate can self-check,
  and enough **hidden** cases to catch the obvious shortcuts (empty input,
  single element, negatives, maximum size).
- Weight hidden cases higher than public ones.
- Provide starter code for every allowed language, with the I/O plumbing
  already written. Candidates should spend their time on the problem.
- Provide at least one reference solution. It is answer-key material and is
  never returned to a candidate.

### Behavioral questions

Every behavioral, situational or leadership question **must** have a rubric
with at least one criterion. Each criterion needs a `maxScore` and, ideally,
level descriptors — those descriptors are what make two interviewers score
the same answer the same way.

---

## Deduplication

Before a question is persisted, its text is **normalised** — case-folded,
whitespace collapsed, punctuation normalised — and a SHA-256
`content_hash` is computed over the normalised text plus the primary skill.

A question whose hash already exists for the same skill is a duplicate. In
an interactive create it returns `409 DUPLICATE_QUESTION`; in a bulk import
the row is counted as a duplicate and skipped without failing the batch.

Enforcement is in two places: a partial unique index in PostgreSQL
(`WHERE archived_at IS NULL`) and an application-level check. The
application check is not redundant — partial indexes do not exist in the H2
test engine, and the check also produces a usable error message.

Archiving a question frees its hash for reuse.

---

## Bulk import

See [`../question-bank/README.md`](../question-bank/README.md) for the
scripts and [`../question-bank/schema/question-import.schema.json`](../question-bank/schema/question-import.schema.json)
for the format.

The importer:

1. records an import batch;
2. validates every row independently;
3. normalises and hashes the text;
4. skips duplicates (counted, not failed);
5. persists the valid rows;
6. returns per-row errors for the rest.

A bad row never aborts the batch. `importedCount`, `duplicateCount` and
`failedCount` are reported separately, and the full error list stays
available at `GET /api/v1/questions/import/{batchId}/errors`.

Use `--dry-run` to validate without persisting.

| Format | Good for                                            | Cannot express                      |
| ------ | --------------------------------------------------- | ----------------------------------- |
| CSV    | Large flat sets: MCQ, true/false, short answer       | Coding test cases, behavioral rubrics |
| JSON   | Everything, including nested structures               | —                                   |

---

## Versioning

Editing an approved question writes the previous content to
`question_versions` and increments `questions.version`.

Assessments are unaffected: `assessment_questions` stores a **snapshot** of
the question as served, so editing a question never retroactively changes a
completed assessment. A past result remains reproducible.

---

## Coverage reporting

`GET /api/v1/questions/coverage` returns, per skill, the number of approved
active questions, the configured `target_question_count` (default 1,000) and
the resulting percentage. The administrator dashboard renders the same data.

The bundled seed and sample sets do **not** meet the 1,000-per-category
target, and the platform does not pretend otherwise — the coverage endpoint
reports real counts, so the gap is always visible. Grow the bank with the
import tooling.

For scale: the development seed contains **84 approved questions in total**
(74 written answers and multiple choice, 10 coding challenges) spread across
roughly 40 skills. Against a 1,000-question target per skill that is well
under one percent of a single skill's goal. The seed exists so that every
screen has something truthful in it on first boot — the selection engine has
questions to choose from, the reviewer has answers to mark, and the coverage
report has a real gap to display. It is not a starting point you can
interview against.
