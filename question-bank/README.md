# Question bank

Tooling and reference material for growing the Next Round Prep question bank.

| Directory           | Contents                                                      |
| ------------------- | ------------------------------------------------------------- |
| `schema/`           | JSON Schema for the bulk import format                         |
| `import-templates/` | Empty CSV and JSON templates with every supported column       |
| `samples/`          | Small, valid, ready-to-import example files                    |

The authoring and review workflow itself is documented in
[`../docs/question-bank-guide.md`](../docs/question-bank-guide.md).

---

## Who may add questions

| Role                     | Author | Import | Approve |
| ------------------------ | ------ | ------ | ------- |
| Administrator            | yes    | yes    | yes     |
| Candidate                | yes    | yes    | no      |
| Recruiter / Interviewer  | **no** | **no** | no      |

Candidate-authored questions are forced to `PENDING_REVIEW` regardless of
what the payload requests, and are invisible to the interview engine until an
administrator approves them. The recruiter/interviewer role is excluded from
authoring entirely.

---

## Importing

```bash
# Linux / macOS
./scripts/import-questions.sh \
  --file question-bank/samples/java-core-sample.json \
  --email admin@nextroundprep.dev

# Windows PowerShell
./scripts/import-questions.ps1 `
  -File question-bank/samples/java-core-sample.json `
  -Email admin@nextroundprep.dev
```

Add `--dry-run` / `-DryRun` to validate without persisting anything.

Both scripts call `POST /api/v1/questions/import`, which:

1. parses the file (CSV or JSON) and records an import batch;
2. validates every row against the rules in `schema/`;
3. normalises the question text and computes a SHA-256 content hash;
4. rejects rows whose hash already exists for the same primary skill;
5. persists the valid rows and returns a per-row error report for the rest.

A failing row never aborts the batch. The response reports
`importedCount`, `duplicateCount` and `failedCount` separately, and the full
error list is retrievable at
`GET /api/v1/questions/import/{batchId}/errors`.

---

## Validating locally

The JSON files can be checked against `schema/question-import.schema.json`
before upload with any JSON Schema 2020-12 validator, for example:

```bash
npx ajv-cli validate \
  --spec=draft2020 \
  -s question-bank/schema/question-import.schema.json \
  -d question-bank/samples/java-core-sample.json
```

The server re-validates everything regardless; local validation just gives a
faster feedback loop.

---

## CSV versus JSON

CSV is convenient for large sets of flat questions (MCQ, true/false, short
answer). It cannot express coding challenges with test cases or behavioral
rubrics, because those are nested structures — use JSON for those types.

| Question types                                   | CSV | JSON |
| ------------------------------------------------ | --- | ---- |
| MCQ, true/false, short answer, long form, scenario | yes | yes  |
| Coding challenges with test cases                  | no  | yes  |
| Behavioral questions with rubrics                  | no  | yes  |

---

## Coverage targets

The specification sets a target of 1,000+ questions for each major category.
The bundled seed and sample data do **not** meet that target and are not
presented as if they do.

Live coverage is reported by
`GET /api/v1/questions/coverage`, which returns, per skill, the number of
approved active questions against `skills.target_question_count` and the
resulting percentage. The administrator dashboard renders the same data, so
the gap between the current bank and the target is always visible rather than
assumed.
