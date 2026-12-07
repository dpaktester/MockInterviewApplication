-- ===========================================================================
-- V8: Code submissions and execution results
-- ---------------------------------------------------------------------------
-- `kind = 'RUN'`    -> candidate pressed Run. PUBLIC test cases only.
-- `kind = 'SUBMIT'` -> candidate pressed Submit. PUBLIC + HIDDEN test cases.
--
-- code_execution_results.visibility mirrors the test case visibility so the
-- candidate-facing projection can drop HIDDEN rows at the SQL level. A
-- candidate sees aggregate hidden-test pass counts, never hidden stdin,
-- expected output, or their own program's stdout for a hidden case.
-- ===========================================================================

CREATE TABLE code_submissions (
    id                     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    candidate_user_id      UUID         NOT NULL,
    coding_challenge_id    UUID         NOT NULL,
    assessment_question_id UUID,
    session_id             UUID,
    language               VARCHAR(30)  NOT NULL,
    source_code            TEXT         NOT NULL,
    stdin                  TEXT,
    kind                   VARCHAR(10)  NOT NULL DEFAULT 'RUN',
    status                 VARCHAR(30)  NOT NULL DEFAULT 'QUEUED',
    status_detail          VARCHAR(1000),
    compile_output         TEXT,
    total_tests            INTEGER      NOT NULL DEFAULT 0,
    passed_tests           INTEGER      NOT NULL DEFAULT 0,
    score                  NUMERIC(6, 2),
    max_score              NUMERIC(6, 2),
    total_time_ms          INTEGER,
    max_memory_kb          INTEGER,
    runner_provider        VARCHAR(40),
    created_at             TIMESTAMPTZ  NOT NULL DEFAULT now(),
    completed_at           TIMESTAMPTZ,
    CONSTRAINT fk_submissions_user FOREIGN KEY (candidate_user_id)
        REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_submissions_challenge FOREIGN KEY (coding_challenge_id)
        REFERENCES coding_challenges (id) ON DELETE CASCADE,
    CONSTRAINT fk_submissions_aq FOREIGN KEY (assessment_question_id)
        REFERENCES assessment_questions (id) ON DELETE SET NULL,
    CONSTRAINT fk_submissions_session FOREIGN KEY (session_id)
        REFERENCES assessment_sessions (id) ON DELETE SET NULL,
    CONSTRAINT ck_submissions_kind CHECK (kind IN ('RUN', 'SUBMIT')),
    CONSTRAINT ck_submissions_status CHECK (status IN
        ('QUEUED', 'RUNNING', 'COMPLETED', 'COMPILE_ERROR', 'RUNTIME_ERROR',
         'TIME_LIMIT_EXCEEDED', 'MEMORY_LIMIT_EXCEEDED', 'FAILED',
         'RUNNER_UNAVAILABLE', 'RUNNER_NOT_CONFIGURED', 'REJECTED')),
    CONSTRAINT ck_submissions_tests CHECK (passed_tests >= 0 AND total_tests >= 0)
);

CREATE INDEX ix_submissions_user ON code_submissions (candidate_user_id, created_at DESC);
CREATE INDEX ix_submissions_challenge ON code_submissions (coding_challenge_id);
CREATE INDEX ix_submissions_aq ON code_submissions (assessment_question_id);
CREATE INDEX ix_submissions_session ON code_submissions (session_id);

CREATE TABLE code_execution_results (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    submission_id UUID         NOT NULL,
    test_case_id  UUID,
    test_case_name VARCHAR(150),
    visibility    VARCHAR(10)  NOT NULL DEFAULT 'HIDDEN',
    status        VARCHAR(30)  NOT NULL,
    passed        BOOLEAN      NOT NULL DEFAULT FALSE,
    exit_code     INTEGER,
    stdout        TEXT,
    stderr        TEXT,
    execution_time_ms INTEGER,
    memory_kb     INTEGER,
    weight        NUMERIC(5, 2) NOT NULL DEFAULT 1.00,
    display_order INTEGER      NOT NULL DEFAULT 0,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT fk_exec_results_submission FOREIGN KEY (submission_id)
        REFERENCES code_submissions (id) ON DELETE CASCADE,
    CONSTRAINT fk_exec_results_test_case FOREIGN KEY (test_case_id)
        REFERENCES coding_test_cases (id) ON DELETE SET NULL,
    CONSTRAINT ck_exec_results_visibility CHECK (visibility IN ('PUBLIC', 'HIDDEN')),
    CONSTRAINT ck_exec_results_status CHECK (status IN
        ('PASSED', 'FAILED', 'COMPILE_ERROR', 'RUNTIME_ERROR',
         'TIME_LIMIT_EXCEEDED', 'MEMORY_LIMIT_EXCEEDED', 'INTERNAL_ERROR', 'SKIPPED'))
);

CREATE INDEX ix_exec_results_submission ON code_execution_results (submission_id, visibility);
