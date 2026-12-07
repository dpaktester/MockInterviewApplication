-- ===========================================================================
-- V3: Candidate profiles and self-declared skills
-- ---------------------------------------------------------------------------
-- Experience is captured as EXACT years + months (spec 5). Candidates are
-- never forced into a band; `total_experience_months` is a generated column
-- so band resolution and question filtering are simple integer comparisons.
-- ===========================================================================

CREATE TABLE candidate_profiles (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id            UUID        NOT NULL,
    headline           VARCHAR(200),
    bio                VARCHAR(2000),
    target_job_role_id UUID,
    experience_years   INTEGER     NOT NULL DEFAULT 0,
    experience_months  INTEGER     NOT NULL DEFAULT 0,
    -- Denormalised convenience column kept in sync by the entity lifecycle
    -- (@PrePersist/@PreUpdate). Deliberately NOT a PostgreSQL generated
    -- column so the identical mapping works on the H2-backed fast test suite.
    total_experience_months INTEGER NOT NULL DEFAULT 0,
    target_seniority   VARCHAR(120),
    preferred_language VARCHAR(40),
    target_company     VARCHAR(150),
    industry           VARCHAR(150),
    location           VARCHAR(150),
    phone              VARCHAR(40),
    linkedin_url       VARCHAR(300),
    github_url         VARCHAR(300),
    onboarding_completed BOOLEAN   NOT NULL DEFAULT FALSE,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_candidate_profiles_user UNIQUE (user_id),
    CONSTRAINT fk_candidate_profiles_user FOREIGN KEY (user_id)
        REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_candidate_profiles_role FOREIGN KEY (target_job_role_id)
        REFERENCES job_roles (id) ON DELETE SET NULL,
    CONSTRAINT ck_candidate_experience_years CHECK (experience_years BETWEEN 0 AND 60),
    CONSTRAINT ck_candidate_experience_months CHECK (experience_months BETWEEN 0 AND 11)
);

CREATE INDEX ix_candidate_profiles_role ON candidate_profiles (target_job_role_id);
CREATE INDEX ix_candidate_profiles_experience ON candidate_profiles (total_experience_months);

CREATE TABLE candidate_skills (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    candidate_profile_id UUID        NOT NULL,
    skill_id             UUID        NOT NULL,
    proficiency          VARCHAR(20) NOT NULL DEFAULT 'BEGINNER',
    years_experience     NUMERIC(4, 1) NOT NULL DEFAULT 0,
    self_rating          INTEGER,
    focus                BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_candidate_skills UNIQUE (candidate_profile_id, skill_id),
    CONSTRAINT fk_candidate_skills_profile FOREIGN KEY (candidate_profile_id)
        REFERENCES candidate_profiles (id) ON DELETE CASCADE,
    CONSTRAINT fk_candidate_skills_skill FOREIGN KEY (skill_id)
        REFERENCES skills (id) ON DELETE CASCADE,
    CONSTRAINT ck_candidate_skills_proficiency
        CHECK (proficiency IN ('BEGINNER', 'INTERMEDIATE', 'ADVANCED', 'EXPERT')),
    CONSTRAINT ck_candidate_skills_rating CHECK (self_rating IS NULL OR self_rating BETWEEN 1 AND 5),
    CONSTRAINT ck_candidate_skills_years CHECK (years_experience >= 0)
);

CREATE INDEX ix_candidate_skills_skill ON candidate_skills (skill_id);
