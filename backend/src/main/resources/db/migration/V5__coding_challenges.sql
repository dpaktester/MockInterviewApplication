-- ===========================================================================
-- V5: Coding challenges, language support, test cases, reference solutions
-- ---------------------------------------------------------------------------
-- CRITICAL SECURITY BOUNDARY (spec 8 & 9):
--   * `coding_test_cases.visibility = 'HIDDEN'` rows and every row in
--     `reference_solutions` are answer-key material. They are NEVER loaded
--     into a candidate-facing DTO and NEVER serialised to the browser.
--     Repository methods that serve candidates filter on visibility='PUBLIC'
--     at the SQL level rather than filtering in Java, so a mapping mistake
--     cannot leak them.
--   * Candidate code is executed only by the external isolated runner.
--     See docs/code-execution-security.md.
-- ===========================================================================

CREATE TABLE coding_challenges (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    question_id          UUID         NOT NULL,
    problem_statement    TEXT         NOT NULL,
    constraints_text     TEXT,
    input_spec           TEXT,
    output_spec          TEXT,
    sample_io_json       TEXT,
    time_limit_ms        INTEGER      NOT NULL DEFAULT 5000,
    memory_limit_mb      INTEGER      NOT NULL DEFAULT 256,

    -- Answer-key material.
    expected_approach    TEXT,
    complexity_expectation VARCHAR(200),
    evaluation_rules_json TEXT,

    -- For SQL challenges: DDL+DML executed against a disposable, read-only
    -- scratch database before the candidate query runs.
    sql_schema_setup     TEXT,
    challenge_kind       VARCHAR(30)  NOT NULL DEFAULT 'ALGORITHM',

    created_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_coding_challenges_question UNIQUE (question_id),
    CONSTRAINT fk_coding_challenges_question FOREIGN KEY (question_id)
        REFERENCES questions (id) ON DELETE CASCADE,
    CONSTRAINT ck_coding_challenges_time_limit CHECK (time_limit_ms BETWEEN 100 AND 60000),
    CONSTRAINT ck_coding_challenges_memory CHECK (memory_limit_mb BETWEEN 16 AND 2048),
    CONSTRAINT ck_coding_challenges_kind CHECK (challenge_kind IN
        ('ALGORITHM', 'SQL', 'DEBUGGING', 'CODE_REVIEW', 'API_IMPLEMENTATION',
         'FRONTEND_COMPONENT', 'TEST_AUTOMATION', 'CONFIGURATION', 'LOG_ANALYSIS'))
);

-- --------------------------------------------------------------------------
-- coding_challenge_languages
-- ---------------------------------------------------------------------------
-- Drives the IDE language dropdown. The frontend only offers languages that
-- are BOTH enabled here AND present in the runner's allowlist (spec 9).
-- --------------------------------------------------------------------------
CREATE TABLE coding_challenge_languages (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    coding_challenge_id UUID        NOT NULL,
    language            VARCHAR(30) NOT NULL,
    starter_code        TEXT,
    enabled             BOOLEAN     NOT NULL DEFAULT TRUE,
    display_order       INTEGER     NOT NULL DEFAULT 0,
    CONSTRAINT uq_challenge_language UNIQUE (coding_challenge_id, language),
    CONSTRAINT fk_challenge_language_challenge FOREIGN KEY (coding_challenge_id)
        REFERENCES coding_challenges (id) ON DELETE CASCADE,
    CONSTRAINT ck_challenge_language CHECK (language IN
        ('JAVA', 'PYTHON', 'JAVASCRIPT', 'TYPESCRIPT', 'CSHARP', 'CPP', 'C',
         'GO', 'KOTLIN', 'RUBY', 'PHP', 'SQL', 'BASH'))
);

-- --------------------------------------------------------------------------
-- coding_test_cases
-- --------------------------------------------------------------------------
CREATE TABLE coding_test_cases (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    coding_challenge_id UUID         NOT NULL,
    name                VARCHAR(150) NOT NULL,
    stdin               TEXT,
    expected_output     TEXT         NOT NULL,
    visibility          VARCHAR(10)  NOT NULL DEFAULT 'HIDDEN',
    weight              NUMERIC(5, 2) NOT NULL DEFAULT 1.00,
    comparison_mode     VARCHAR(20)  NOT NULL DEFAULT 'TRIMMED_EXACT',
    display_order       INTEGER      NOT NULL DEFAULT 0,
    CONSTRAINT fk_test_cases_challenge FOREIGN KEY (coding_challenge_id)
        REFERENCES coding_challenges (id) ON DELETE CASCADE,
    CONSTRAINT ck_test_cases_visibility CHECK (visibility IN ('PUBLIC', 'HIDDEN')),
    CONSTRAINT ck_test_cases_weight CHECK (weight > 0),
    CONSTRAINT ck_test_cases_comparison CHECK (comparison_mode IN
        ('EXACT', 'TRIMMED_EXACT', 'IGNORE_WHITESPACE', 'IGNORE_CASE', 'NUMERIC_TOLERANCE', 'UNORDERED_LINES'))
);

CREATE INDEX ix_test_cases_challenge_visibility
    ON coding_test_cases (coding_challenge_id, visibility);

-- --------------------------------------------------------------------------
-- reference_solutions - answer key, admin-only
-- --------------------------------------------------------------------------
CREATE TABLE reference_solutions (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    coding_challenge_id UUID        NOT NULL,
    language            VARCHAR(30) NOT NULL,
    source_code         TEXT        NOT NULL,
    notes               TEXT,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_reference_solutions UNIQUE (coding_challenge_id, language),
    CONSTRAINT fk_reference_solutions_challenge FOREIGN KEY (coding_challenge_id)
        REFERENCES coding_challenges (id) ON DELETE CASCADE
);
