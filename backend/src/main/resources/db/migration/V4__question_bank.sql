-- ===========================================================================
-- V4: Question bank
-- ---------------------------------------------------------------------------
-- Security note (spec 8): `expected_answer`, `rubric_json` and
-- `question_options.is_correct` are ANSWER KEY material. They are never
-- projected into candidate-facing DTOs - see QuestionCandidateView in the
-- backend and docs/api-documentation.md.
--
-- Authoring rule (final line of the spec): CANDIDATES and ADMINISTRATORS may
-- author questions; RECRUITER/INTERVIEWER may not. Candidate-authored rows
-- are forced to review_status = 'PENDING_REVIEW' and are invisible to the
-- interview engine until an administrator approves them.
-- ===========================================================================

CREATE TABLE questions (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    public_ref            VARCHAR(40)  NOT NULL,
    question_text         TEXT         NOT NULL,
    question_type         VARCHAR(40)  NOT NULL,
    job_family_id         UUID,
    primary_skill_id      UUID         NOT NULL,
    topic                 VARCHAR(150),
    subtopic              VARCHAR(150),
    min_experience_months INTEGER      NOT NULL DEFAULT 0,
    max_experience_months INTEGER,
    seniority_band        VARCHAR(60),
    difficulty            VARCHAR(20)  NOT NULL,

    -- Answer-key material. Never exposed to candidates.
    expected_answer       TEXT,
    rubric_json           TEXT,
    explanation           TEXT,

    max_score             NUMERIC(6, 2) NOT NULL DEFAULT 1.00,
    weight                NUMERIC(5, 2) NOT NULL DEFAULT 1.00,
    estimated_time_seconds INTEGER     NOT NULL DEFAULT 90,

    source                VARCHAR(200),
    author_user_id        UUID,
    review_status         VARCHAR(30)  NOT NULL DEFAULT 'DRAFT',
    approved_by_user_id   UUID,
    approved_at           TIMESTAMPTZ,
    rejection_reason      VARCHAR(1000),

    version               INTEGER      NOT NULL DEFAULT 1,
    active                BOOLEAN      NOT NULL DEFAULT TRUE,
    archived_at           TIMESTAMPTZ,

    -- Duplicate detection: SHA-256 over the normalised question text plus the
    -- primary skill. Enforced by a partial unique index below.
    content_hash          VARCHAR(64)  NOT NULL,
    normalized_text       TEXT         NOT NULL,

    ai_generated          BOOLEAN      NOT NULL DEFAULT FALSE,
    import_batch_id       UUID,
    organization_id       UUID,
    created_by_user_id    UUID,
    created_at            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT uq_questions_public_ref UNIQUE (public_ref),
    CONSTRAINT fk_questions_job_family FOREIGN KEY (job_family_id)
        REFERENCES job_families (id) ON DELETE SET NULL,
    CONSTRAINT fk_questions_primary_skill FOREIGN KEY (primary_skill_id)
        REFERENCES skills (id) ON DELETE RESTRICT,
    CONSTRAINT fk_questions_author FOREIGN KEY (author_user_id)
        REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT fk_questions_approver FOREIGN KEY (approved_by_user_id)
        REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT fk_questions_creator FOREIGN KEY (created_by_user_id)
        REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT fk_questions_organization FOREIGN KEY (organization_id)
        REFERENCES organizations (id) ON DELETE SET NULL,

    CONSTRAINT ck_questions_type CHECK (question_type IN (
        'MCQ_SINGLE', 'MCQ_MULTI', 'TRUE_FALSE', 'SHORT_ANSWER', 'LONG_FORM',
        'CODE_OUTPUT_PREDICTION', 'SQL_OUTPUT_PREDICTION',
        'CODING_CHALLENGE', 'DEBUGGING', 'CODE_REVIEW', 'TEST_CASE_DESIGN',
        'SQL_QUERY', 'API_DESIGN', 'SYSTEM_DESIGN', 'ARCHITECTURE_TRADEOFF',
        'INCIDENT_SIMULATION', 'ROOT_CAUSE_ANALYSIS',
        'RESUME_BASED', 'JD_BASED', 'BEHAVIORAL', 'SITUATIONAL',
        'LEADERSHIP_SCENARIO'
    )),
    CONSTRAINT ck_questions_difficulty CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD', 'EXPERT')),
    CONSTRAINT ck_questions_review_status CHECK (review_status IN (
        'DRAFT', 'PENDING_REVIEW', 'APPROVED', 'REJECTED', 'ARCHIVED'
    )),
    CONSTRAINT ck_questions_experience_range CHECK (
        max_experience_months IS NULL OR max_experience_months >= min_experience_months
    ),
    CONSTRAINT ck_questions_min_experience CHECK (min_experience_months >= 0),
    CONSTRAINT ck_questions_max_score CHECK (max_score > 0),
    CONSTRAINT ck_questions_estimated_time CHECK (estimated_time_seconds > 0),
    CONSTRAINT ck_questions_version CHECK (version >= 1)
);

-- Duplicate detection: the same normalised text may not exist twice for the
-- same skill among non-archived rows. Archived rows are excluded so a retired
-- question does not permanently block re-authoring.
CREATE UNIQUE INDEX uq_questions_content_hash_active
    ON questions (primary_skill_id, content_hash)
    WHERE archived_at IS NULL;

-- Primary interview-engine selection path: approved + active questions for a
-- skill, filtered by difficulty and experience window.
CREATE INDEX ix_questions_selection
    ON questions (primary_skill_id, review_status, active, difficulty, min_experience_months);
CREATE INDEX ix_questions_job_family ON questions (job_family_id);
CREATE INDEX ix_questions_type ON questions (question_type);
CREATE INDEX ix_questions_review_status ON questions (review_status);
CREATE INDEX ix_questions_author ON questions (author_user_id);
CREATE INDEX ix_questions_import_batch ON questions (import_batch_id);
CREATE INDEX ix_questions_topic ON questions (topic);

-- --------------------------------------------------------------------------
-- question_options (MCQ / multi-select / true-false)
-- --------------------------------------------------------------------------
CREATE TABLE question_options (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    question_id   UUID         NOT NULL,
    option_label  VARCHAR(10)  NOT NULL,
    option_text   TEXT         NOT NULL,
    -- Answer key. Stripped from every candidate-facing response.
    is_correct    BOOLEAN      NOT NULL DEFAULT FALSE,
    explanation   TEXT,
    display_order INTEGER      NOT NULL DEFAULT 0,
    CONSTRAINT uq_question_options_label UNIQUE (question_id, option_label),
    CONSTRAINT fk_question_options_question FOREIGN KEY (question_id)
        REFERENCES questions (id) ON DELETE CASCADE
);

CREATE INDEX ix_question_options_question ON question_options (question_id);

-- --------------------------------------------------------------------------
-- question_skills (secondary skill coverage) / tags / prerequisites
-- --------------------------------------------------------------------------
CREATE TABLE question_skills (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    question_id UUID NOT NULL,
    skill_id    UUID NOT NULL,
    weight      NUMERIC(5, 2) NOT NULL DEFAULT 1.00,
    CONSTRAINT uq_question_skills UNIQUE (question_id, skill_id),
    CONSTRAINT fk_question_skills_question FOREIGN KEY (question_id)
        REFERENCES questions (id) ON DELETE CASCADE,
    CONSTRAINT fk_question_skills_skill FOREIGN KEY (skill_id)
        REFERENCES skills (id) ON DELETE CASCADE
);

CREATE INDEX ix_question_skills_skill ON question_skills (skill_id);

CREATE TABLE question_tags (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    question_id UUID         NOT NULL,
    tag         VARCHAR(80)  NOT NULL,
    CONSTRAINT uq_question_tags UNIQUE (question_id, tag),
    CONSTRAINT fk_question_tags_question FOREIGN KEY (question_id)
        REFERENCES questions (id) ON DELETE CASCADE
);

CREATE INDEX ix_question_tags_tag ON question_tags (tag);

CREATE TABLE question_prerequisites (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    question_id   UUID         NOT NULL,
    prerequisite  VARCHAR(150) NOT NULL,
    CONSTRAINT uq_question_prerequisites UNIQUE (question_id, prerequisite),
    CONSTRAINT fk_question_prerequisites_question FOREIGN KEY (question_id)
        REFERENCES questions (id) ON DELETE CASCADE
);

-- --------------------------------------------------------------------------
-- question_versions - immutable JSON snapshot per edit (spec 8: versioning)
-- --------------------------------------------------------------------------
CREATE TABLE question_versions (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    question_id    UUID        NOT NULL,
    version        INTEGER     NOT NULL,
    snapshot_json  TEXT        NOT NULL,
    change_summary VARCHAR(1000),
    created_by_user_id UUID,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_question_versions UNIQUE (question_id, version),
    CONSTRAINT fk_question_versions_question FOREIGN KEY (question_id)
        REFERENCES questions (id) ON DELETE CASCADE,
    CONSTRAINT fk_question_versions_user FOREIGN KEY (created_by_user_id)
        REFERENCES users (id) ON DELETE SET NULL
);

-- --------------------------------------------------------------------------
-- question_import_batches / question_import_errors
-- --------------------------------------------------------------------------
CREATE TABLE question_import_batches (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    filename           VARCHAR(300) NOT NULL,
    format             VARCHAR(20)  NOT NULL,
    status             VARCHAR(30)  NOT NULL DEFAULT 'PENDING',
    total_rows         INTEGER      NOT NULL DEFAULT 0,
    imported_count     INTEGER      NOT NULL DEFAULT 0,
    failed_count       INTEGER      NOT NULL DEFAULT 0,
    duplicate_count    INTEGER      NOT NULL DEFAULT 0,
    dry_run            BOOLEAN      NOT NULL DEFAULT FALSE,
    uploaded_by_user_id UUID,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    completed_at       TIMESTAMPTZ,
    CONSTRAINT fk_import_batches_user FOREIGN KEY (uploaded_by_user_id)
        REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT ck_import_batches_format CHECK (format IN ('CSV', 'JSON')),
    CONSTRAINT ck_import_batches_status CHECK (status IN
        ('PENDING', 'PROCESSING', 'COMPLETED', 'COMPLETED_WITH_ERRORS', 'FAILED'))
);

CREATE INDEX ix_import_batches_created ON question_import_batches (created_at DESC);

CREATE TABLE question_import_errors (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    batch_id    UUID         NOT NULL,
    row_number  INTEGER      NOT NULL,
    error_code  VARCHAR(60)  NOT NULL,
    message     VARCHAR(2000) NOT NULL,
    field_name  VARCHAR(120),
    raw_row     TEXT,
    CONSTRAINT fk_import_errors_batch FOREIGN KEY (batch_id)
        REFERENCES question_import_batches (id) ON DELETE CASCADE
);

CREATE INDEX ix_import_errors_batch ON question_import_errors (batch_id);

ALTER TABLE questions
    ADD CONSTRAINT fk_questions_import_batch FOREIGN KEY (import_batch_id)
        REFERENCES question_import_batches (id) ON DELETE SET NULL;

-- --------------------------------------------------------------------------
-- question_review_records - full approval audit trail
-- --------------------------------------------------------------------------
CREATE TABLE question_review_records (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    question_id      UUID        NOT NULL,
    reviewer_user_id UUID,
    action           VARCHAR(30) NOT NULL,
    previous_status  VARCHAR(30) NOT NULL,
    new_status       VARCHAR(30) NOT NULL,
    comments         VARCHAR(2000),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_review_records_question FOREIGN KEY (question_id)
        REFERENCES questions (id) ON DELETE CASCADE,
    CONSTRAINT fk_review_records_reviewer FOREIGN KEY (reviewer_user_id)
        REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT ck_review_records_action CHECK (action IN
        ('SUBMITTED', 'APPROVED', 'REJECTED', 'ARCHIVED', 'REOPENED', 'EDITED'))
);

CREATE INDEX ix_review_records_question ON question_review_records (question_id);
