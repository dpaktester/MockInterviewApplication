-- ===========================================================================
-- V7: Assessment templates, sessions, served questions and answers
-- ---------------------------------------------------------------------------
-- An assessment_session is one mock interview run. It may combine any of the
-- three assessment types (OBJECTIVE / CODING / BEHAVIORAL) - spec 9.
--
-- Questions are SNAPSHOT-SERVED: assessment_questions pins the exact question
-- row and max_score at serve time, so later edits to the question bank cannot
-- retroactively change a completed interview's scoring.
-- ===========================================================================

CREATE TABLE assessment_templates (
    id                     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name                   VARCHAR(200) NOT NULL,
    description            VARCHAR(2000),
    job_role_id            UUID,
    organization_id        UUID,
    total_duration_minutes INTEGER      NOT NULL DEFAULT 60,
    objective_weight       NUMERIC(5, 2) NOT NULL DEFAULT 30.00,
    coding_weight          NUMERIC(5, 2) NOT NULL DEFAULT 50.00,
    behavioral_weight      NUMERIC(5, 2) NOT NULL DEFAULT 20.00,
    adaptive               BOOLEAN      NOT NULL DEFAULT FALSE,
    negative_marking       BOOLEAN      NOT NULL DEFAULT FALSE,
    negative_marking_factor NUMERIC(4, 3) NOT NULL DEFAULT 0.250,
    allow_review           BOOLEAN      NOT NULL DEFAULT TRUE,
    allow_question_reuse   BOOLEAN      NOT NULL DEFAULT FALSE,
    active                 BOOLEAN      NOT NULL DEFAULT TRUE,
    created_by_user_id     UUID,
    created_at             TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at             TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT fk_templates_role FOREIGN KEY (job_role_id)
        REFERENCES job_roles (id) ON DELETE SET NULL,
    CONSTRAINT fk_templates_org FOREIGN KEY (organization_id)
        REFERENCES organizations (id) ON DELETE CASCADE,
    CONSTRAINT fk_templates_creator FOREIGN KEY (created_by_user_id)
        REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT ck_templates_duration CHECK (total_duration_minutes BETWEEN 5 AND 480),
    CONSTRAINT ck_templates_weights CHECK (
        objective_weight >= 0 AND coding_weight >= 0 AND behavioral_weight >= 0
        AND (objective_weight + coding_weight + behavioral_weight) > 0
    ),
    CONSTRAINT ck_templates_negative_factor CHECK (negative_marking_factor BETWEEN 0 AND 1)
);

CREATE INDEX ix_templates_role ON assessment_templates (job_role_id);
CREATE INDEX ix_templates_org ON assessment_templates (organization_id);

CREATE TABLE assessment_sections (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    template_id             UUID         NOT NULL,
    section_type            VARCHAR(20)  NOT NULL,
    title                   VARCHAR(200) NOT NULL,
    display_order           INTEGER      NOT NULL DEFAULT 0,
    question_count          INTEGER      NOT NULL DEFAULT 10,
    duration_minutes        INTEGER      NOT NULL DEFAULT 20,
    weight                  NUMERIC(5, 2) NOT NULL DEFAULT 1.00,
    difficulty_distribution_json TEXT,
    skill_filter_json       TEXT,
    CONSTRAINT fk_sections_template FOREIGN KEY (template_id)
        REFERENCES assessment_templates (id) ON DELETE CASCADE,
    CONSTRAINT ck_sections_type CHECK (section_type IN ('OBJECTIVE', 'CODING', 'BEHAVIORAL')),
    CONSTRAINT ck_sections_question_count CHECK (question_count > 0),
    CONSTRAINT ck_sections_duration CHECK (duration_minutes > 0)
);

CREATE INDEX ix_sections_template ON assessment_sections (template_id);

-- --------------------------------------------------------------------------
-- assessment_sessions
-- --------------------------------------------------------------------------
CREATE TABLE assessment_sessions (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    candidate_user_id    UUID         NOT NULL,
    template_id          UUID,
    job_role_id          UUID,
    resume_id            UUID,
    job_description_id   UUID,
    organization_id      UUID,
    title                VARCHAR(250) NOT NULL,
    status               VARCHAR(30)  NOT NULL DEFAULT 'CREATED',
    mode                 VARCHAR(20)  NOT NULL DEFAULT 'FULL_INTERVIEW',
    adaptive             BOOLEAN      NOT NULL DEFAULT FALSE,
    requested_duration_minutes INTEGER NOT NULL DEFAULT 60,
    difficulty_preference VARCHAR(20) NOT NULL DEFAULT 'BALANCED',
    experience_months_snapshot INTEGER NOT NULL DEFAULT 0,
    objective_weight     NUMERIC(5, 2) NOT NULL DEFAULT 30.00,
    coding_weight        NUMERIC(5, 2) NOT NULL DEFAULT 50.00,
    behavioral_weight    NUMERIC(5, 2) NOT NULL DEFAULT 20.00,
    configuration_json   TEXT,
    started_at           TIMESTAMPTZ,
    expires_at           TIMESTAMPTZ,
    submitted_at         TIMESTAMPTZ,
    completed_at         TIMESTAMPTZ,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT fk_sessions_candidate FOREIGN KEY (candidate_user_id)
        REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_sessions_template FOREIGN KEY (template_id)
        REFERENCES assessment_templates (id) ON DELETE SET NULL,
    CONSTRAINT fk_sessions_role FOREIGN KEY (job_role_id)
        REFERENCES job_roles (id) ON DELETE SET NULL,
    CONSTRAINT fk_sessions_resume FOREIGN KEY (resume_id)
        REFERENCES resumes (id) ON DELETE SET NULL,
    CONSTRAINT fk_sessions_jd FOREIGN KEY (job_description_id)
        REFERENCES job_descriptions (id) ON DELETE SET NULL,
    CONSTRAINT fk_sessions_org FOREIGN KEY (organization_id)
        REFERENCES organizations (id) ON DELETE SET NULL,
    CONSTRAINT ck_sessions_status CHECK (status IN
        ('CREATED', 'IN_PROGRESS', 'SUBMITTED', 'EVALUATING', 'COMPLETED', 'EXPIRED', 'ABANDONED')),
    CONSTRAINT ck_sessions_mode CHECK (mode IN ('FULL_INTERVIEW', 'PRACTICE', 'SINGLE_SECTION')),
    CONSTRAINT ck_sessions_difficulty CHECK (difficulty_preference IN
        ('EASY', 'BALANCED', 'HARD', 'ADAPTIVE')),
    CONSTRAINT ck_sessions_duration CHECK (requested_duration_minutes BETWEEN 5 AND 480)
);

CREATE INDEX ix_sessions_candidate ON assessment_sessions (candidate_user_id, created_at DESC);
CREATE INDEX ix_sessions_status ON assessment_sessions (status);
CREATE INDEX ix_sessions_org ON assessment_sessions (organization_id);

CREATE TABLE assessment_session_sections (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id       UUID         NOT NULL,
    section_type     VARCHAR(20)  NOT NULL,
    title            VARCHAR(200) NOT NULL,
    display_order    INTEGER      NOT NULL DEFAULT 0,
    duration_minutes INTEGER      NOT NULL DEFAULT 20,
    weight           NUMERIC(5, 2) NOT NULL DEFAULT 1.00,
    status           VARCHAR(20)  NOT NULL DEFAULT 'NOT_STARTED',
    started_at       TIMESTAMPTZ,
    completed_at     TIMESTAMPTZ,
    CONSTRAINT fk_session_sections_session FOREIGN KEY (session_id)
        REFERENCES assessment_sessions (id) ON DELETE CASCADE,
    CONSTRAINT ck_session_sections_type CHECK (section_type IN ('OBJECTIVE', 'CODING', 'BEHAVIORAL')),
    CONSTRAINT ck_session_sections_status CHECK (status IN
        ('NOT_STARTED', 'IN_PROGRESS', 'COMPLETED'))
);

CREATE INDEX ix_session_sections_session ON assessment_session_sections (session_id);

-- --------------------------------------------------------------------------
-- assessment_questions - the served question list for one session
-- --------------------------------------------------------------------------
CREATE TABLE assessment_questions (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id         UUID         NOT NULL,
    session_section_id UUID         NOT NULL,
    question_id        UUID         NOT NULL,
    display_order      INTEGER      NOT NULL DEFAULT 0,
    assigned_difficulty VARCHAR(20) NOT NULL,
    max_score          NUMERIC(6, 2) NOT NULL DEFAULT 1.00,
    status             VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    served_at          TIMESTAMPTZ,
    CONSTRAINT uq_assessment_questions UNIQUE (session_id, question_id),
    CONSTRAINT fk_aq_session FOREIGN KEY (session_id)
        REFERENCES assessment_sessions (id) ON DELETE CASCADE,
    CONSTRAINT fk_aq_section FOREIGN KEY (session_section_id)
        REFERENCES assessment_session_sections (id) ON DELETE CASCADE,
    CONSTRAINT fk_aq_question FOREIGN KEY (question_id)
        REFERENCES questions (id) ON DELETE RESTRICT,
    CONSTRAINT ck_aq_status CHECK (status IN ('PENDING', 'ANSWERED', 'SKIPPED', 'FLAGGED')),
    CONSTRAINT ck_aq_difficulty CHECK (assigned_difficulty IN ('EASY', 'MEDIUM', 'HARD', 'EXPERT'))
);

CREATE INDEX ix_aq_session_order ON assessment_questions (session_id, display_order);
CREATE INDEX ix_aq_section ON assessment_questions (session_section_id);
CREATE INDEX ix_aq_question ON assessment_questions (question_id);

-- --------------------------------------------------------------------------
-- candidate_answers
-- ---------------------------------------------------------------------------
-- Autosave target. One row per served question, upserted as the candidate
-- types or changes a selection (spec 9: autosave and resume).
-- --------------------------------------------------------------------------
CREATE TABLE candidate_answers (
    id                     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    assessment_question_id UUID          NOT NULL,
    session_id             UUID          NOT NULL,
    answer_text            TEXT,
    boolean_answer         BOOLEAN,
    is_correct             BOOLEAN,
    awarded_score          NUMERIC(6, 2),
    max_score              NUMERIC(6, 2) NOT NULL DEFAULT 1.00,
    auto_scored            BOOLEAN       NOT NULL DEFAULT FALSE,
    evaluation_source      VARCHAR(30)   NOT NULL DEFAULT 'NONE',
    evaluator_notes        TEXT,
    requires_human_review  BOOLEAN       NOT NULL DEFAULT FALSE,
    time_spent_seconds     INTEGER       NOT NULL DEFAULT 0,
    answered_at            TIMESTAMPTZ,
    created_at             TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at             TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_candidate_answers_aq UNIQUE (assessment_question_id),
    CONSTRAINT fk_answers_aq FOREIGN KEY (assessment_question_id)
        REFERENCES assessment_questions (id) ON DELETE CASCADE,
    CONSTRAINT fk_answers_session FOREIGN KEY (session_id)
        REFERENCES assessment_sessions (id) ON DELETE CASCADE,
    CONSTRAINT ck_answers_evaluation_source CHECK (evaluation_source IN
        ('NONE', 'AUTO_OBJECTIVE', 'AUTO_TESTS', 'RUBRIC_HEURISTIC', 'AI_ASSISTED', 'HUMAN')),
    CONSTRAINT ck_answers_time_spent CHECK (time_spent_seconds >= 0)
);

CREATE INDEX ix_answers_session ON candidate_answers (session_id);

-- Selected options for MCQ / multi-select answers (no native arrays).
CREATE TABLE candidate_answer_options (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    candidate_answer_id UUID NOT NULL,
    question_option_id  UUID NOT NULL,
    CONSTRAINT uq_candidate_answer_options UNIQUE (candidate_answer_id, question_option_id),
    CONSTRAINT fk_cao_answer FOREIGN KEY (candidate_answer_id)
        REFERENCES candidate_answers (id) ON DELETE CASCADE,
    CONSTRAINT fk_cao_option FOREIGN KEY (question_option_id)
        REFERENCES question_options (id) ON DELETE CASCADE
);

CREATE INDEX ix_cao_answer ON candidate_answer_options (candidate_answer_id);
