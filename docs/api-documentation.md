# API documentation

The live, always-accurate reference is the generated OpenAPI document:

| Resource          | URL                                              |
| ----------------- | ------------------------------------------------ |
| Swagger UI        | `http://localhost:8080/swagger-ui/index.html`     |
| OpenAPI JSON      | `http://localhost:8080/v3/api-docs`               |

This document describes the conventions that the generated reference does not
express: authentication, the error contract, pagination, the role matrix and
the rules that keep answer-key material off the wire.

---

## Base path and versioning

All endpoints are under `/api/v1`. Breaking changes get a new version
segment; additive changes do not.

---

## Authentication

Stateless JWT bearer authentication.

| Endpoint                          | Method | Auth | Purpose                                  |
| --------------------------------- | ------ | ---- | ---------------------------------------- |
| `/api/v1/auth/register`           | POST   | no   | Create a candidate account                |
| `/api/v1/auth/login`              | POST   | no   | Exchange credentials for a token pair     |
| `/api/v1/auth/refresh`            | POST   | no   | Rotate a refresh token for a new pair     |
| `/api/v1/auth/logout`             | POST   | yes  | Revoke the presented refresh token        |
| `/api/v1/auth/password/forgot`    | POST   | no   | Request a password reset                  |
| `/api/v1/auth/password/reset`     | POST   | no   | Complete a password reset                 |

```http
POST /api/v1/auth/login
Content-Type: application/json

{ "email": "candidate@nextroundprep.dev", "password": "..." }
```

```json
{
  "accessToken": "eyJhbGciOi...",
  "refreshToken": "f1a2...",
  "tokenType": "Bearer",
  "expiresInSeconds": 900
}
```

Send the access token on every protected request:

```http
Authorization: Bearer eyJhbGciOi...
```

**Token lifetimes.** Access tokens are short-lived (15 minutes by default,
`NRP_JWT_ACCESS_TTL_MINUTES`). Refresh tokens last 14 days
(`NRP_JWT_REFRESH_TTL_DAYS`) and are **rotated on every use**: the old one
is immediately invalidated. Presenting an already-rotated refresh token is
treated as theft and revokes the entire chain.

Only a hash of each refresh token is stored, so a database compromise does
not yield usable tokens.

---

## Error contract

Every error — validation, authorization, conflict, unexpected — uses one
shape:

```json
{
  "timestamp": "2026-01-15T10:30:00Z",
  "status": 400,
  "error": "VALIDATION_FAILED",
  "message": "Request validation failed",
  "path": "/api/v1/questions",
  "traceId": "0af7651916cd43dd",
  "fieldErrors": [
    { "field": "difficulty", "message": "must be one of EASY, MEDIUM, HARD, EXPERT" }
  ]
}
```

`fieldErrors` is present only for validation failures.

| Status | `error` code             | Meaning                                              |
| ------ | ------------------------ | ---------------------------------------------------- |
| 400    | `VALIDATION_FAILED`      | Request body or parameters failed validation          |
| 400    | `MALFORMED_REQUEST`      | Body could not be parsed                              |
| 401    | `UNAUTHENTICATED`        | Missing, expired or invalid access token              |
| 403    | `FORBIDDEN`              | Authenticated but not permitted                       |
| 404    | `NOT_FOUND`              | Resource does not exist, or is not visible to you     |
| 409    | `CONFLICT`               | State conflict, e.g. submitting a finished assessment |
| 409    | `DUPLICATE_QUESTION`     | Content hash already exists for this skill            |
| 409    | `NO_QUESTIONS_AVAILABLE` | No approved question matches the requested configuration |
| 413    | `PAYLOAD_TOO_LARGE`      | Upload or source submission exceeds the limit         |
| 415    | `UNSUPPORTED_MEDIA_TYPE` | Unsupported upload or import format                   |
| 422    | `UNKNOWN_REFERENCE`      | A referenced id in the body does not exist            |
| 422    | `RUNNER_NOT_CONFIGURED`  | Code execution requested with no runner configured    |
| 429    | `RATE_LIMITED`           | Too many requests; see `Retry-After`                  |
| 500    | `INTERNAL_ERROR`         | Unexpected failure; `traceId` correlates to the log   |

Error responses never include stack traces, SQL, or internal class names.
Authorization failures on resources you do not own return `404`, not `403`,
so the API does not confirm that a resource exists.

---

## Pagination, sorting and filtering

List endpoints accept `page` (0-based), `size` (default 20, max 100) and
`sort` (`field,asc|desc`, repeatable).

```http
GET /api/v1/questions?page=0&size=20&sort=createdAt,desc&difficulty=HARD
```

```json
{
  "content": [],
  "page": 0,
  "size": 20,
  "totalElements": 0,
  "totalPages": 0,
  "first": true,
  "last": true
}
```

---

## Role matrix

| Area                           | Candidate | Recruiter | Admin |
| ------------------------------ | --------- | --------- | ----- |
| Own profile and résumé          | yes       | —         | yes   |
| Take an assessment              | yes       | —         | yes   |
| View own results                | yes       | —         | yes   |
| **Author a question**           | **yes**\* | **no**    | yes   |
| **Bulk import questions**       | **yes**\* | **no**    | yes   |
| Approve / reject a question     | no        | no        | yes   |
| Create an assessment template   | no        | yes       | yes   |
| Invite a candidate              | no        | yes       | yes   |
| View any candidate's results    | no        | yes       | yes   |
| Leave interview feedback        | no        | yes       | yes   |
| Manage the catalog              | no        | no        | yes   |
| Manage users and roles          | no        | no        | yes   |
| View the audit log              | no        | no        | yes   |
| Change application settings     | no        | no        | yes   |

\* Candidate-authored questions are forced to `PENDING_REVIEW` regardless of
the submitted payload, and are not servable until an administrator approves
them.

The recruiter/interviewer role cannot author or import questions. This is
enforced at the service layer, not only in the UI.

---

## Answer-key protection

The following are **never** returned to a candidate while an assessment is in
progress, on any endpoint:

- `questions.expectedAnswer` and `questions.rubricJson`
- `questionOptions.isCorrect`
- coding test cases with `visibility = HIDDEN` (input and expected output)
- all reference solutions

Candidate-facing queries filter these in SQL rather than in a DTO mapper, so
a mapping mistake cannot leak them. For hidden test cases a candidate
receives pass/fail only.

After an assessment is submitted and scored, the review view exposes
explanations and correct answers for the questions that were served.

---

## Endpoint groups

| Prefix                       | Purpose                                                   |
| ---------------------------- | --------------------------------------------------------- |
| `/api/v1/auth`               | Registration, login, refresh, logout, password reset       |
| `/api/v1/users`              | Account management; `/users/me` for the current principal  |
| `/api/v1/candidates`         | Candidate profiles and declared skills                      |
| `/api/v1/catalog`            | Job families, roles, skills, technologies, experience bands |
| `/api/v1/questions`          | Question CRUD, search, review workflow                      |
| `/api/v1/questions/import`   | Bulk CSV/JSON import and per-row error reports              |
| `/api/v1/questions/coverage` | Live approved-question counts against per-skill targets     |
| `/api/v1/coding`             | Coding challenges, run and submit                           |
| `/api/v1/documents`          | Résumé and job-description upload and parsing               |
| `/api/v1/assessments`        | Templates, configuration, sessions, answers, submission     |
| `/api/v1/sessions/{id}/result` | Scores, breakdowns, recompute, PDF and CSV export         |
| `/api/v1/rubrics`            | Behavioral rubric catalogue                                 |
| `/api/v1/answers/{id}/rubric-scores` | Reviewer marks against behavioral rubrics          |
| `/api/v1/feedback`           | Candidate and interviewer feedback                          |
| `/api/v1/recruiter`          | Organisation-scoped review queue (read-only)                |
| `/api/v1/admin`              | Users, roles, settings, audit log                           |
| `/actuator/health`           | Liveness and readiness probes                               |

---

## Assessment sessions

A session is created from the interview setup wizard payload. The engine
selects questions at creation time and snapshots them, so the served set is
stable even if the question bank changes mid-interview.

| Path                                            | Method | Description                                             |
| ----------------------------------------------- | ------ | ------------------------------------------------------- |
| `/api/v1/assessments`                           | POST   | Run the setup wizard and create a session (`201`)        |
| `/api/v1/assessments`                           | GET    | List your sessions (paged, `status` filter)              |
| `/api/v1/assessments/{id}`                      | GET    | Session detail with sections and progress                |
| `/api/v1/assessments/{id}/start`                | POST   | Move `CREATED` → `IN_PROGRESS` and start the clock       |
| `/api/v1/assessments/{id}/questions`            | GET    | All served questions, answer key stripped                |
| `/api/v1/assessments/{id}/questions/next`       | GET    | Next unanswered question, or `204` when none remain      |
| `/api/v1/assessments/{id}/questions/{qid}`      | GET    | A single served question                                 |
| `/api/v1/assessments/{id}/questions/{qid}/answer` | PUT  | Autosave an answer (upsert, idempotent)                  |
| `/api/v1/assessments/{id}/questions/{qid}/skip` | POST   | Mark a question skipped                                  |
| `/api/v1/assessments/{id}/review`               | GET    | Answered/skipped/flagged state for the review screen     |
| `/api/v1/assessments/{id}/submit`               | POST   | Submit, auto-score objective sections, close the session |
| `/api/v1/assessments/{id}/abandon`              | POST   | Abandon an open session                                  |

Notes:

- Section weights are normalised to 100 across **only** the selected
  sections, so an objective-only interview scores out of 100.
- Question counts are derived from the time budget using per-type pacing.
- The selection engine relaxes the difficulty mix first, then the per-skill
  spread. The experience window and the no-duplicates rule are never
  relaxed. An empty pool returns `409 NO_QUESTIONS_AVAILABLE`.
- Expiry is evaluated lazily on access, so a stale session transitions to
  `EXPIRED` the next time it is touched.
- Another candidate's session returns `404`, so ids cannot be probed.
- A served question carries `codingChallengeId` when its type is a coding
  type (`CODING_CHALLENGE`, `DEBUGGING`, `SQL_QUERY`), and omits it
  otherwise. It is the handle the IDE passes to
  `/api/v1/coding/challenges/{id}`; the served question deliberately never
  exposes the underlying question id.

---

## Coding challenges

| Method | Path | Roles | Purpose |
| ------ | ---- | ----- | ------- |
| `GET` | `/api/v1/coding/challenges/{id}` | authenticated | Challenge statement, limits, enabled languages and **public** sample cases only |
| `POST` | `/api/v1/coding/challenges/{id}/run` | authenticated | Execute against the public samples. Never scored, never counted as an attempt |
| `POST` | `/api/v1/coding/challenges/{id}/submit` | authenticated | Execute against every case (public + hidden) and score |
| `GET` | `/api/v1/coding/challenges/{id}/submissions` | authenticated | Paged submission history for the calling user on this challenge |
| `GET` | `/api/v1/coding/submissions/{submissionId}` | owner | A single submission with its per-case results |

Run/submit body:

```json
{
  "language": "JAVA",
  "sourceCode": "class Main { ... }",
  "assessmentQuestionId": "3f1c..."
}
```

`assessmentQuestionId` is optional. It is only when present that a `submit`
produces a `score`; a standalone practice submission reports pass counters
alone.

### Execution and scoring rules

- **Run** uses `PUBLIC` cases only. **Submit** uses all cases. Hidden cases
  are never enumerated in a response — they are reduced to the
  `hiddenTestCount` / `hiddenTestsPassed` integers.
- Scoring is partial credit: `score = questionMaxScore × (weight of passed
  cases ÷ total weight)`.
- Correctness is decided in-process by the output comparator, never by the
  execution provider, so the provider is never sent the expected output.
  Comparison modes: `EXACT`, `TRIMMED`, `IGNORE_WHITESPACE`,
  `IGNORE_CASE`, `NUMERIC_TOLERANCE`, `UNORDERED_LINES`.
- A compile error short-circuits: only one execution is dispatched, the
  compiler output is attached to the submission, and every remaining case is
  recorded as `SKIPPED`.
- The effective CPU limit is `min(challenge time limit, nrp.runner.cpu-time-limit-seconds)`,
  so configuration can only ever tighten a challenge's own limit.
- Captured `stdout`/`stderr` are truncated at 20 000 characters.

### Coding error responses

| Status | `error` | When |
| ------ | ------- | ---- |
| `400` | `VALIDATION_ERROR` | Language not enabled for the challenge, or not in the server allowlist |
| `413` | `PAYLOAD_TOO_LARGE` | Source exceeds `nrp.runner.max-source-length` (default 64 000) |
| `422` | `RUNNER_NOT_CONFIGURED` | Execution is disabled or no provider is configured. Nothing is persisted |
| `404` | `NOT_FOUND` | Unknown challenge, or a submission belonging to another user |

A runner failure that happens *mid-flight* is different: the submission is
persisted with status `RUNNER_UNAVAILABLE` and returned with `200`, so the
candidate's history stays complete and auditable.

---

## Documents

Résumés and job descriptions feed the setup wizard: the parser proposes
skills and a years-of-experience figure, and the candidate confirms them.
Everything the parser produces is a *proposal*, never an applied fact.

### Résumés

| Endpoint | Method | Purpose |
| --- | --- | --- |
| `/api/v1/documents/resumes` | POST | Upload a résumé (`multipart/form-data`, field `file`), `201` |
| `/api/v1/documents/resumes` | GET | Your résumés, newest first (summary form) |
| `/api/v1/documents/resumes/{id}` | GET | Detail, including extracted text and skill proposals |
| `/api/v1/documents/resumes/{id}/skills` | PUT | Confirm and/or reject proposed skills |
| `/api/v1/documents/resumes/{id}` | DELETE | Remove the row and the stored file (`204`) |

A résumé is visible to **its owner only** — administrators included. No
feature needs a third party to read one, so nothing may.

**A parse failure is not a request failure.** Uploading is optional, and the
wizard falls back to the declared role, skills and experience. An unreadable
file therefore still returns `201`, with `parseStatus` carrying the reason:

| `parseStatus` | Meaning |
| --- | --- |
| `COMPLETED` | Text extracted; `skills` holds the proposals |
| `UNSUPPORTED` | The file was read but held no text — typically a scan with no text layer |
| `FAILED` | The file could not be parsed; `parseError` explains why |

Each proposal carries a `confidence` (a name match scores higher than an
alias; repeated mentions raise it, capped below certainty) and a short
`evidenceSnippet` so the candidate can see *why* it was suggested. Matching
is whole-word and dictionary-based, chosen for precision: "Java" never
matches "JavaScript".

The summary form in the list response omits `extractedText` and the
proposals; fetch the detail when you need them.

`PUT .../skills` takes `{ "confirmedIds": [...], "rejectedIds": [...] }`.
Both lists empty is a `400` rather than a silent no-op, an id appearing in
both is a `400`, and an id belonging to a different résumé is a `404` —
ignoring it would make a typo look like a successful save.

### Job descriptions

| Endpoint | Method | Purpose |
| --- | --- | --- |
| `/api/v1/documents/job-descriptions` | POST | Create from pasted text (`201`) |
| `/api/v1/documents/job-descriptions/upload` | POST | Create from an uploaded file (`201`) |
| `/api/v1/documents/job-descriptions` | GET | Paged list of what you may read |
| `/api/v1/documents/job-descriptions/{id}` | GET | Detail with matched skills |
| `/api/v1/documents/job-descriptions/{id}` | PUT | Edit (owner only) |
| `/api/v1/documents/job-descriptions/{id}` | DELETE | Remove (owner only, `204`) |

A job description is private until its owner sets `shared`, which widens it
to that owner's organisation and no further. Two users who both have *no*
organisation are not colleagues, so a shared description never leaks to
them. Sharing grants read access only: edit and delete stay with the owner,
and a colleague attempting either gets `404`, not `403`.

Matched skills are split into `CORE` and `SECONDARY` by confidence. An edit
re-matches skills **only when the text actually changed**, so an unrelated
title or sharing change cannot silently reset confirmed flags.

### Upload errors

| Status | Code | When |
| --- | --- | --- |
| `400` | `VALIDATION_FAILED` | No file, or an empty one |
| `413` | `PAYLOAD_TOO_LARGE` | Over `nrp.storage.max-file-size-mb` |
| `415` | `UNSUPPORTED_FORMAT` | The declared content type is not on the allowlist |

Only PDF, DOCX and plain text are accepted, by allowlist. The declared
content type is not trusted for parsing: the leading bytes decide which
parser runs. Stored filenames are generated UUIDs, never the uploaded name.

### Using a document in the wizard

`POST /api/v1/assessments` accepts `resumeId` and `jobDescriptionId`. The
résumé must be the caller's own and the job description must be one they may
read; anything else is a `422 UNKNOWN_REFERENCE`.

---

## Results and reporting

A result is computed lazily on first read of a submitted session, then
persisted. Computation is a pure function of the stored answers, code
submissions and rubric marks, so a reviewer can mark behavioral answers
afterwards and recompute without drift.

| Method | Path | Roles | Purpose |
| ------ | ---- | ----- | ------- |
| `GET` | `/api/v1/sessions/{id}/result` | owner, admin, same-org recruiter | Full results dashboard payload |
| `POST` | `/api/v1/sessions/{id}/result/recompute` | admin, recruiter | Recompute after behavioral marking |
| `GET` | `/api/v1/sessions/{id}/result/export.csv` | as for read | CSV report (`text/plain`, attachment) |
| `GET` | `/api/v1/sessions/{id}/result/export.pdf` | as for read | PDF report (`application/pdf`, attachment) |
| `GET` | `/api/v1/candidates/{id}/progress-history` | self, admin | Scores over time, oldest first |
| `GET` | `/api/v1/rubrics` | admin, recruiter | Active behavioral rubric catalogue |
| `GET` | `/api/v1/answers/{id}/rubric-scores` | admin, recruiter | Marks recorded against one answer |
| `PUT` | `/api/v1/answers/{id}/rubric-scores` | admin, recruiter | Upsert a mark for one rubric |

### Scoring rules

- Configured section weights are renormalised across only the sections the
  interview actually used, so an objective-only interview scores out of 100.
- Section percentages are floored at `0` and capped at `100`.
- A coding question is scored from its latest scored submission:
  `maxScore × weighted test pass rate`. A human mark on the same answer
  overrides the sandbox score.
- A behavioral answer scores the mean of its rubric fractions × the question
  maximum. An **unmarked** behavioral answer scores `0` *and* sets
  `requiresHumanReview`, so a provisional zero is never presented as final.
- An AI-assisted mark counts toward the score but keeps the result flagged.
- Readiness bands: `STRONG` ≥ 85, `READY` ≥ 70, `APPROACHING` ≥ 55,
  `DEVELOPING` ≥ 35, otherwise `NOT_READY`.

### Response shape

Beyond the headline score the payload carries `objective`, `coding` and
`behavioral` section views (each with configured weight, normalised weight
and weighted contribution), `skillScores`, `topicScores`,
`difficultyScores`, `strengths`, `improvementAreas`, `recommendedTopics`,
`suggestedPractice` and `calculation` — an ordered list of the arithmetic
steps. The weighted contributions always sum to `overallPercentage`, which
is asserted by the test suite.

`suggestedPractice` entries carry no answer key and exclude every question
already served in the session.

Every response, and both exports, carry the same `disclaimer`: the score is
a practice indicator, not a hiring prediction.

### Errors

| Status | `error` | When |
| ------ | ------- | ---- |
| `400` | `VALIDATION_FAILED` | The session has not been submitted yet, or a mark exceeds the rubric maximum |
| `403` | `FORBIDDEN` | A candidate attempting to mark an answer or force a recompute |
| `404` | `NOT_FOUND` | Unknown session, another candidate's session, or another candidate's progress history |

---

## Recruiter review

| Path | Method | Purpose |
| ---- | ------ | ------- |
| `/api/v1/recruiter/sessions` | GET | The review queue, paged |
| `/api/v1/recruiter/sessions/{sessionId}/answers` | GET | Every answer in one session, for review |

`GET /api/v1/recruiter/sessions` also allows `ROLE_ORG_MANAGER` for
organization-scoped session summaries. Managers cannot read individual answers;
`GET /api/v1/recruiter/sessions/{sessionId}/answers` requires
`ROLE_RECRUITER` or `ROLE_ADMIN`. Filters: `candidateId`, `status`.
Sortable by `createdAt`, `submittedAt`, `status`; default `createdAt,desc`.

Scope is applied **in the query**, not by filtering the page afterwards, so
the reported `totalElements` never reveals the size of another organisation's
candidate pool and a page is never short:

- an administrator sees every session;
- a recruiter or organization manager sees sessions belonging to their own
  organisation;
- a recruiter or organization manager with no organisation gets `403` rather
  than an empty page,
  because an empty queue reads like "no candidates yet" rather than
  "your account is not attached to an organisation".

A session with no organisation is a candidate's private practice run and is
invisible to every recruiter, however the ids line up.

Each row carries `sessionId`, `candidateId`, `candidateName`,
`candidateEmail`, `title`, `jobRoleTitle`, `status`, `submittedAt`,
`createdAt` and `scored`. `overallPercentage`, `readinessLevel` and
`requiresHumanReview` are `null`/`false` until the session has been scored.
The row is deliberately thin — enough to choose what to open next, not a bulk
export of candidate performance.

This controller is **read-only by design**. Recruiters may not author or
import questions (specification §8 and the role matrix above); keeping the
recruiter surface free of write endpoints is what stops that rule from being
re-opened by accident.

### Reviewing the answers

`GET /api/v1/recruiter/sessions/{sessionId}/answers` returns every answer in
display order, each carrying `answerId`, `assessmentQuestionId`,
`displayOrder`, `publicRef`, `questionText`, `questionType`, `section`,
`expectedAnswer`, `rubricJson`, `answerText`, `booleanAnswer`, `correct`,
`awardedScore`, `maxScore`, `autoScored`, `evaluationSource`,
`evaluatorNotes`, `requiresHumanReview`, `timeSpentSeconds` and `answeredAt`.

This is the **only** endpoint that hands out an `answerId`, which
`PUT /api/v1/answers/{answerId}/rubric-scores` requires — the
candidate-facing DTOs expose just the assessment-question id. Without it the
manual review workflow has no entry point.

Unlike the candidate's view it includes the model answer and rubric, because
the reviewer is expected to judge the response against them. Access goes
through the shared session guard, so a recruiter outside the owning
organisation gets `404` (the guard masks sessions it will not disclose)
rather than an empty list that would read like an unanswered session.

---

## Feedback

Two different things are both called "feedback", and they have different
visibility rules.

| Path | Method | Purpose |
| ---- | ------ | ------- |
| `/api/v1/feedback/sessions/{sessionId}/interview` | PUT | Create or edit the caller's interview write-up |
| `/api/v1/feedback/sessions/{sessionId}/interview` | GET | Write-ups the caller may see on this session |
| `/api/v1/feedback/sessions/{sessionId}/candidate` | PUT | Create or edit the candidate's own note |
| `/api/v1/feedback/sessions/{sessionId}/candidate` | GET | Candidate notes on this session |
| `/api/v1/feedback/candidate/{feedbackId}` | DELETE | Remove a candidate note (`204`) |

Both `PUT`s are **upserts keyed by (session, author)**: submitting twice edits
the existing entry rather than accumulating near-duplicates in a review queue.

**Interview feedback** is confidential. It is written by `ROLE_RECRUITER` or
`ROLE_ADMIN` on a session they can already read, and it is readable by **its
author and administrators only** — not by a recruiter's colleagues, and never
by the candidate it describes. Visibility is per-author rather than
per-organisation deliberately: a recruiter who knew a colleague would later
read their unfiltered write-up would start writing for that audience instead
of honestly. Body: `overallRecommendation` (required; one of `STRONG_NO`,
`NO`, `NEUTRAL`, `YES`, `STRONG_YES`), `strengths`, `concerns`, `notes`,
`competencyRatingsJson`. Saving audits `INTERVIEW_FEEDBACK_SAVED` with the
recommendation only — the prose is not copied into an audit row, which is read
by more people than the feedback itself.

**Candidate feedback** is the candidate's own note on how a sitting went.
Only the candidate who sat the session may write one; anyone who can read the
session can read it, which is the point of leaving it. Body: `content`
(required, non-blank, ≤ 10 000 chars) and an optional `rating` of 1–5.

### Errors

| Status | `error` | When |
| ------ | ------- | ---- |
| `400` | `VALIDATION_FAILED` | Blank `content`, a `rating` outside 1–5, or a missing `overallRecommendation` |
| `403` | `FORBIDDEN` | A candidate reading or writing interview feedback, or anyone but the session owner leaving a candidate note |
| `404` | `NOT_FOUND` | A session the caller may not read, or a candidate note belonging to someone else |

Deleting someone else's note returns `404`, not `403`: a `403` would confirm
the note exists.

---

## Administration

All endpoints below require `ROLE_ADMIN`. A caller with any other role gets
`403`; an unauthenticated caller gets `401`.

| Path | Method | Purpose |
| ---- | ------ | ------- |
| `/api/v1/admin/stats` | GET | Platform counters for the administrator dashboard |
| `/api/v1/admin/audit-events` | GET | Paged audit log, filterable |
| `/api/v1/admin/audit-events/types` | GET | Distinct event types, for the filter dropdown |
| `/api/v1/admin/settings` | GET | Runtime settings, optionally narrowed by `category` |
| `/api/v1/admin/settings/{key}` | GET | One setting |
| `/api/v1/admin/settings/{key}` | PUT | Change one setting |

### Statistics

`GET /api/v1/admin/stats` returns counts only — no personal data:

```json
{
  "totalUsers": 142,
  "usersByRole": { "ROLE_CANDIDATE": 128, "ROLE_RECRUITER": 11, "ROLE_ADMIN": 3 },
  "totalQuestions": 940,
  "questionsByReviewStatus": { "APPROVED": 812, "PENDING_REVIEW": 96, "REJECTED": 32 },
  "totalSessions": 611,
  "sessionsByStatus": { "COMPLETED": 488, "IN_PROGRESS": 17, "ABANDONED": 106 },
  "completedSessions": 488,
  "totalCodeSubmissions": 1204,
  "weakestCoverage": [
    { "skillId": "…", "skillName": "Concurrency", "approvedQuestions": 2, "targetQuestions": 20 }
  ],
  "auditEventsLast24h": 318
}
```

`weakestCoverage` is built from every active skill, not only skills that
already have questions, so a skill with zero approved questions appears at the
top rather than being invisible.

### Audit log

`GET /api/v1/admin/audit-events` accepts `eventType`, `resourceType`,
`actorUserId`, `from`, `to` (ISO-8601 instants), plus the standard `page`,
`size` and `sort`. Sorting is limited to `createdAt` and `eventType`; the
default is `createdAt,desc`.

Recorded event types include `USER_REGISTERED`, `LOGIN_SUCCEEDED`,
`LOGIN_FAILED`, `PASSWORD_CHANGED`, `PASSWORD_RESET_COMPLETED`,
`USER_CREATED`, `USER_ROLES_CHANGED`, `USER_STATUS_CHANGED`, `USER_DISABLED`,
`QUESTION_APPROVED`, `QUESTION_REJECTED`, `QUESTION_ARCHIVED`,
`QUESTION_BULK_IMPORT` and `SETTING_UPDATED`.

Two properties are worth knowing when reading this log:

- **Writes never fail the action.** An audit row is written in its own
  transaction and a failure to write it is logged, not raised. A rolled-back
  action therefore still leaves its attempt on record, which is exactly the
  case worth keeping.
- **Details are redacted before storage.** The `details` payload is filtered
  against a deny-list (`password`, `token`, `secret`, `credential`, `apiKey`,
  `authorization`, `cookie`, `expectedOutput`, `answerKey`, `solution`, …)
  applied recursively to nested objects, and long values are truncated. A
  password or answer key cannot reach the table even if a caller passes a whole
  request object.

### Settings

Settings are typed (`STRING`, `INTEGER`, `DECIMAL`, `BOOLEAN`, `JSON`) and the
value is validated against the declared type before it is stored, so a bad
value is rejected rather than discovered at read time.

```http
PUT /api/v1/admin/settings/assessment.default.question.count
{ "value": "25" }
```

| Status | `error` | When |
| ------ | ------- | ---- |
| `400` | `VALIDATION_FAILED` | Value does not parse as the declared type, or the setting is not editable at runtime |
| `404` | `NOT_FOUND` | Unknown setting key |

Settings flagged non-editable (`editable: false`) are returned by the read
endpoints but refused by `PUT`: they describe decisions the running code
depends on and are changed by deploying, not by typing into a form. Secrets
are never stored here — they come from environment variables only.

---

## Rate limiting

Every `/api/**` request passes through a fixed-window counter. The caller is
identified by user id when authenticated and by client address otherwise, so
one abusive account cannot spend a shared office IP's allowance and changing
address cannot reset a signed-in caller's count.

| Bucket     | Paths                                          | Default    |
| ---------- | ---------------------------------------------- | ---------- |
| `AUTH`     | `/api/v1/auth/**`                              | 10 / min   |
| `CODE_RUN` | `/api/v1/coding/**/run` and `.../submit`       | 12 / min   |
| `API`      | everything else under `/api/`                  | 300 / min  |

Exceeding a limit returns `429` with a `Retry-After` header and the standard
error body (`error: "RATE_LIMITED"`). Limits are configurable via
`NRP_RATE_LIMIT_*` and disabled in the test profile.

`X-Forwarded-For` is **ignored** unless `NRP_RATE_LIMIT_TRUST_FORWARDED_FOR=true`,
because a forged header would otherwise let one attacker look like an endless
stream of new clients. Enable it only when every request arrives through a
reverse proxy that overwrites the header — which is true of the bundled
compose stack, where nginx fronts the API.

The counter is in memory and per instance: with several replicas each enforces
its own share. It is a brute-force and cost control, not an exact quota.

---

## Uploads

Résumé and job-description uploads accept PDF, DOCX and TXT up to
`NRP_UPLOAD_MAX_FILE_SIZE` (10 MB by default). The declared content type is
not trusted: the file's actual type is verified before parsing, and anything
else is rejected with `415`.
