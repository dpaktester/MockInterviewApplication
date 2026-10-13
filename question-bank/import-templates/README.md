# Import templates

| File                        | Use for                                                      |
| --------------------------- | ------------------------------------------------------------ |
| `questions-template.csv`    | Flat question types in bulk (MCQ, true/false, short answer)    |
| `questions-template.json`   | Any question type, including coding challenges and rubrics     |

Working examples live in [`../samples/`](../samples).

---

## CSV columns

| Column                                  | Required           | Notes                                                                 |
| --------------------------------------- | ------------------ | --------------------------------------------------------------------- |
| `externalId`                            | no                 | Your identifier; echoed back in the error report so failures are easy to locate |
| `questionText`                          | **yes**            | 10–20,000 characters                                                   |
| `questionType`                          | **yes**            | See the enum in `../schema/question-import.schema.json`                 |
| `jobFamily`                             | no                 | Code or name; must already exist in the catalog                        |
| `primarySkill`                          | **yes**            | Code or name; must already exist in the catalog                        |
| `additionalSkills`, `technologies`, `tags` | no              | Pipe-separated, e.g. `collections\|generics`                            |
| `topic`, `subtopic`                     | no                 | Free text, used for topic-level score breakdowns                       |
| `difficulty`                            | **yes**            | `EASY`, `MEDIUM`, `HARD`, `EXPERT`                                      |
| `minExperienceMonths`                   | no (default `0`)   | Inclusive lower bound                                                   |
| `maxExperienceMonths`                   | no                 | Exclusive upper bound; blank means "no upper bound"                     |
| `seniorityBand`                         | no                 | Optional label, e.g. `SENIOR`                                           |
| `maxScore`, `weight`                    | no (default `1`)   | Used by the scoring engine                                              |
| `estimatedTimeSeconds`                  | no (default `90`)  | Drives the assessment time budget                                       |
| `expectedAnswer`                        | type-dependent     | Required for `SHORT_ANSWER`; **answer-key material**                     |
| `explanation`                           | recommended        | Shown in the post-assessment review                                     |
| `optionText1..6`, `optionCorrect1..6`   | type-dependent     | Required for MCQ and true/false; `optionCorrect*` is `true` / `false`   |
| `source`                                | no                 | Attribution, e.g. `Internal`                                            |
| `aiGenerated`                           | no (default `false`) | Flags the row for mandatory human review                              |

### Rules enforced by the importer

- `MCQ_SINGLE` and `TRUE_FALSE` must have exactly one correct option.
- `MCQ_MULTI` must have at least one correct option and at least two options.
- `maxExperienceMonths`, when present, must be greater than or equal to
  `minExperienceMonths`.
- A row whose normalised text hashes to an existing question for the same
  primary skill is reported as a duplicate and skipped, not failed.
- Rows referencing a skill, job family or technology that does not exist in
  the catalog fail with `UNKNOWN_REFERENCE`. Create the catalog entry first.

### Encoding

Save as UTF-8. Quote any field containing a comma, newline or double quote
using standard RFC 4180 rules (`""` to escape a quote inside a quoted field).

---

## JSON

Use JSON for coding challenges (test cases, starter code, reference
solutions) and behavioral questions (rubric criteria). The `defaults` block
lets you set `primarySkill`, `difficulty`, `topic` and similar values once
for the whole file instead of repeating them on every question.

Validate locally before uploading:

```bash
npx ajv-cli validate --spec=draft2020 \
  -s question-bank/schema/question-import.schema.json \
  -d my-questions.json
```
