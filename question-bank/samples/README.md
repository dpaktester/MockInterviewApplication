# Sample question sets

Small, valid, ready-to-import files. Use them to exercise the import
pipeline end to end, or as a style reference when authoring your own.

| File                       | Format | Questions | Covers                                              |
| -------------------------- | ------ | --------- | --------------------------------------------------- |
| `java-core-sample.json`    | JSON   | 6         | MCQ single/multi, true/false, short answer, output prediction, coding challenge with public and hidden test cases |
| `sql-sample.csv`           | CSV    | 5         | Flat MCQ and short-answer rows in the CSV layout      |

Import one with:

```bash
./scripts/import-questions.sh \
  --file question-bank/samples/java-core-sample.json \
  --email admin@nextroundprep.dev \
  --dry-run
```

Drop `--dry-run` to persist.

> These are **samples**, not a question bank. They exist to demonstrate the
> format and to give the import pipeline something real to chew on. See the
> coverage endpoint for actual counts against the 1,000-per-category target.

Both files reference catalog entries (`SOFTWARE_ENGINEERING`, `JAVA`, `SQL`)
that the demo seed creates. Importing against an empty catalog will fail with
`UNKNOWN_REFERENCE` — create the job family and skills first.
