-- ===========================================================================
-- V9: Behavioral rubrics, results, score breakdowns and feedback
-- ---------------------------------------------------------------------------
-- Behavioral scoring is rubric-based, transparent and job-related (spec 9C).
-- Every rubric score carries `evidence` (the quoted candidate text that
-- justified it) and `rationale`. Automated scoring is ADVISORY: `ai_assisted`
-- and `reviewed_by_user_id` make human override a first-class state.
--
-- Deliberately NOT modelled anywhere: personality inference, emotion
-- recognition, biometric proxies, or protected characteristics.
-- ===========================================================================

CREATE TABLE behavioral_rubrics (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code        VARCHAR(60)  NOT NULL,
    competency  VARCHAR(120) NOT NULL,
    name        VARCHAR(200) NOT NULL,
    description VARCHAR(2000),
    max_score   NUMERIC(6, 2) NOT NULL DEFAULT 5.00,
    criteria_json TEXT,
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_behavioral_rubrics_code UNIQUE (code),
    CONSTRAINT ck_behavioral_rubrics_max_score CHECK (max_score > 0)
);

CREATE TABLE question_behavioral_rubrics (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    question_id UUID NOT NULL,
    rubric_id   UUID NOT NULL,
    weight      NUMERIC(5, 2) NOT NULL DEFAULT 1.00,
    CONSTRAINT uq_question_rubrics UNIQUE (question_id, rubric_id),
    CONSTRAINT fk_qbr_question FOREIGN KEY (question_id)
        REFERENCES questions (id) ON DELETE CASCADE,
    CONSTRAINT fk_qbr_rubric FOREIGN KEY (rubric_id)
        REFERENCES behavioral_rubrics (id) ON DELETE CASCADE
);

CREATE TABLE behavioral_rubric_scores (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    candidate_answer_id UUID          NOT NULL,
    rubric_id           UUID          NOT NULL,
    score               NUMERIC(6, 2) NOT NULL,
    max_score           NUMERIC(6, 2) NOT NULL,
    evidence            TEXT,
    rationale           TEXT,
    ai_assisted         BOOLEAN       NOT NULL DEFAULT FALSE,
    reviewed_by_user_id UUID,
    reviewed_at         TIMESTAMPTZ,
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_rubric_scores UNIQUE (candidate_answer_id, rubric_id),
    CONSTRAINT fk_rubric_scores_answer FOREIGN KEY (candidate_answer_id)
        REFERENCES candidate_answers (id) ON DELETE CASCADE,
    CONSTRAINT fk_rubric_scores_rubric FOREIGN KEY (rubric_id)
        REFERENCES behavioral_rubrics (id) ON DELETE CASCADE,
    CONSTRAINT fk_rubric_scores_reviewer FOREIGN KEY (reviewed_by_user_id)
        REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT ck_rubric_scores_range CHECK (score >= 0 AND score <= max_score)
);

CREATE INDEX ix_rubric_scores_answer ON behavioral_rubric_scores (candidate_answer_id);

-- --------------------------------------------------------------------------
-- assessment_results
-- ---------------------------------------------------------------------------
-- `calculation_breakdown_json` stores the full, human-readable derivation of
-- the overall score so the UI can literally show HOW the score was computed
-- (spec 11), including which weights were normalised away when a section was
-- not selected.
-- --------------------------------------------------------------------------
CREATE TABLE assessment_results (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id          UUID          NOT NULL,
    overall_score       NUMERIC(8, 3) NOT NULL DEFAULT 0,
    overall_percentage  NUMERIC(6, 3) NOT NULL DEFAULT 0,
    objective_score     NUMERIC(8, 3),
    objective_max       NUMERIC(8, 3),
    coding_score        NUMERIC(8, 3),
    coding_max          NUMERIC(8, 3),
    behavioral_score    NUMERIC(8, 3),
    behavioral_max      NUMERIC(8, 3),
    coding_test_pass_rate NUMERIC(6, 3),
    readiness_level     VARCHAR(30)   NOT NULL DEFAULT 'DEVELOPING',
    total_time_seconds  INTEGER       NOT NULL DEFAULT 0,
    questions_attempted INTEGER       NOT NULL DEFAULT 0,
    questions_total     INTEGER       NOT NULL DEFAULT 0,
    weights_applied_json      TEXT,
    calculation_breakdown_json TEXT,
    strengths_json      TEXT,
    improvements_json   TEXT,
    recommended_topics_json TEXT,
    requires_human_review BOOLEAN     NOT NULL DEFAULT FALSE,
    computed_at         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_results_session UNIQUE (session_id),
    CONSTRAINT fk_results_session FOREIGN KEY (session_id)
        REFERENCES assessment_sessions (id) ON DELETE CASCADE,
    CONSTRAINT ck_results_readiness CHECK (readiness_level IN
        ('NOT_READY', 'DEVELOPING', 'APPROACHING', 'READY', 'STRONG')),
    CONSTRAINT ck_results_percentage CHECK (overall_percentage BETWEEN 0 AND 100)
);

CREATE TABLE skill_scores (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    result_id           UUID          NOT NULL,
    skill_id            UUID          NOT NULL,
    score               NUMERIC(8, 3) NOT NULL DEFAULT 0,
    max_score           NUMERIC(8, 3) NOT NULL DEFAULT 0,
    percentage          NUMERIC(6, 3) NOT NULL DEFAULT 0,
    questions_attempted INTEGER       NOT NULL DEFAULT 0,
    questions_correct   INTEGER       NOT NULL DEFAULT 0,
    CONSTRAINT uq_skill_scores UNIQUE (result_id, skill_id),
    CONSTRAINT fk_skill_scores_result FOREIGN KEY (result_id)
        REFERENCES assessment_results (id) ON DELETE CASCADE,
    CONSTRAINT fk_skill_scores_skill FOREIGN KEY (skill_id)
        REFERENCES skills (id) ON DELETE CASCADE
);

CREATE TABLE topic_scores (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    result_id           UUID          NOT NULL,
    topic               VARCHAR(150)  NOT NULL,
    score               NUMERIC(8, 3) NOT NULL DEFAULT 0,
    max_score           NUMERIC(8, 3) NOT NULL DEFAULT 0,
    percentage          NUMERIC(6, 3) NOT NULL DEFAULT 0,
    questions_attempted INTEGER       NOT NULL DEFAULT 0,
    questions_correct   INTEGER       NOT NULL DEFAULT 0,
    CONSTRAINT uq_topic_scores UNIQUE (result_id, topic),
    CONSTRAINT fk_topic_scores_result FOREIGN KEY (result_id)
        REFERENCES assessment_results (id) ON DELETE CASCADE
);

CREATE TABLE difficulty_scores (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    result_id           UUID          NOT NULL,
    difficulty          VARCHAR(20)   NOT NULL,
    score               NUMERIC(8, 3) NOT NULL DEFAULT 0,
    max_score           NUMERIC(8, 3) NOT NULL DEFAULT 0,
    percentage          NUMERIC(6, 3) NOT NULL DEFAULT 0,
    questions_attempted INTEGER       NOT NULL DEFAULT 0,
    questions_correct   INTEGER       NOT NULL DEFAULT 0,
    CONSTRAINT uq_difficulty_scores UNIQUE (result_id, difficulty),
    CONSTRAINT fk_difficulty_scores_result FOREIGN KEY (result_id)
        REFERENCES assessment_results (id) ON DELETE CASCADE,
    CONSTRAINT ck_difficulty_scores_value CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD', 'EXPERT'))
);

-- --------------------------------------------------------------------------
-- Feedback
-- --------------------------------------------------------------------------
CREATE TABLE candidate_feedback (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id     UUID        NOT NULL,
    author_user_id UUID        NOT NULL,
    content        TEXT        NOT NULL,
    rating         INTEGER,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_candidate_feedback_session FOREIGN KEY (session_id)
        REFERENCES assessment_sessions (id) ON DELETE CASCADE,
    CONSTRAINT fk_candidate_feedback_author FOREIGN KEY (author_user_id)
        REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_candidate_feedback_rating CHECK (rating IS NULL OR rating BETWEEN 1 AND 5)
);

-- Structured recruiter feedback. Confidential: visible only to the authoring
-- recruiter, their organisation's managers, and administrators - never the
-- candidate.
CREATE TABLE interview_feedback (
    id                     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id             UUID        NOT NULL,
    recruiter_user_id      UUID        NOT NULL,
    overall_recommendation VARCHAR(30) NOT NULL,
    strengths              TEXT,
    concerns               TEXT,
    notes                  TEXT,
    competency_ratings_json TEXT,
    created_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_interview_feedback UNIQUE (session_id, recruiter_user_id),
    CONSTRAINT fk_interview_feedback_session FOREIGN KEY (session_id)
        REFERENCES assessment_sessions (id) ON DELETE CASCADE,
    CONSTRAINT fk_interview_feedback_recruiter FOREIGN KEY (recruiter_user_id)
        REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_interview_feedback_recommendation CHECK (overall_recommendation IN
        ('STRONG_NO', 'NO', 'NEUTRAL', 'YES', 'STRONG_YES'))
);

CREATE INDEX ix_interview_feedback_session ON interview_feedback (session_id);
