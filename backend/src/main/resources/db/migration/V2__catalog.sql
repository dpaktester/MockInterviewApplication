-- ===========================================================================
-- V2: Configurable taxonomy - job families, roles, skills, technologies,
--     role skill requirements and experience bands.
-- ---------------------------------------------------------------------------
-- The entire taxonomy is data, not code: administrators add job families,
-- roles, skills and technologies at runtime without a redeploy (spec 4 & 6).
-- ===========================================================================

-- --------------------------------------------------------------------------
-- job_families / job_roles
-- --------------------------------------------------------------------------
CREATE TABLE job_families (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code          VARCHAR(60)  NOT NULL,
    name          VARCHAR(150) NOT NULL,
    description   VARCHAR(1000),
    display_order INTEGER      NOT NULL DEFAULT 0,
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_job_families_code UNIQUE (code)
);

CREATE TABLE job_roles (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    job_family_id UUID         NOT NULL,
    code          VARCHAR(80)  NOT NULL,
    title         VARCHAR(150) NOT NULL,
    description   VARCHAR(1000),
    display_order INTEGER      NOT NULL DEFAULT 0,
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_job_roles_code UNIQUE (code),
    CONSTRAINT fk_job_roles_family FOREIGN KEY (job_family_id)
        REFERENCES job_families (id) ON DELETE RESTRICT
);

CREATE INDEX ix_job_roles_family ON job_roles (job_family_id);
CREATE INDEX ix_job_roles_active ON job_roles (active);

-- --------------------------------------------------------------------------
-- skill_categories / skills / skill_aliases / technologies
-- --------------------------------------------------------------------------
CREATE TABLE skill_categories (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code          VARCHAR(60)  NOT NULL,
    name          VARCHAR(150) NOT NULL,
    description   VARCHAR(1000),
    display_order INTEGER      NOT NULL DEFAULT 0,
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_skill_categories_code UNIQUE (code)
);

CREATE TABLE skills (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    skill_category_id UUID         NOT NULL,
    code              VARCHAR(80)  NOT NULL,
    name              VARCHAR(150) NOT NULL,
    description       VARCHAR(1000),
    -- Target question-bank size for this skill area (spec 8 defaults to 1000).
    target_question_count INTEGER  NOT NULL DEFAULT 1000,
    display_order     INTEGER      NOT NULL DEFAULT 0,
    active            BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_skills_code UNIQUE (code),
    CONSTRAINT fk_skills_category FOREIGN KEY (skill_category_id)
        REFERENCES skill_categories (id) ON DELETE RESTRICT,
    CONSTRAINT ck_skills_target_count CHECK (target_question_count > 0)
);

CREATE INDEX ix_skills_category ON skills (skill_category_id);
CREATE INDEX ix_skills_active ON skills (active);
CREATE INDEX ix_skills_name_lower ON skills (lower(name));

-- Alternate spellings used by resume / job-description matching
-- ("JS" -> JavaScript, "postgres" -> PostgreSQL, ...).
CREATE TABLE skill_aliases (
    id       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    skill_id UUID         NOT NULL,
    alias    VARCHAR(120) NOT NULL,
    CONSTRAINT fk_skill_aliases_skill FOREIGN KEY (skill_id)
        REFERENCES skills (id) ON DELETE CASCADE
);

CREATE UNIQUE INDEX uq_skill_aliases_alias_lower ON skill_aliases (lower(alias));
CREATE INDEX ix_skill_aliases_skill ON skill_aliases (skill_id);

CREATE TABLE technologies (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    skill_id    UUID         NOT NULL,
    code        VARCHAR(80)  NOT NULL,
    name        VARCHAR(150) NOT NULL,
    vendor      VARCHAR(120),
    description VARCHAR(1000),
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_technologies_code UNIQUE (code),
    CONSTRAINT fk_technologies_skill FOREIGN KEY (skill_id)
        REFERENCES skills (id) ON DELETE CASCADE
);

CREATE INDEX ix_technologies_skill ON technologies (skill_id);

-- --------------------------------------------------------------------------
-- role_skill_requirements
-- --------------------------------------------------------------------------
CREATE TABLE role_skill_requirements (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    job_role_id           UUID        NOT NULL,
    skill_id              UUID        NOT NULL,
    importance            VARCHAR(20) NOT NULL DEFAULT 'CORE',
    min_proficiency       VARCHAR(20) NOT NULL DEFAULT 'BEGINNER',
    min_experience_months INTEGER     NOT NULL DEFAULT 0,
    max_experience_months INTEGER,
    weight                NUMERIC(5, 2) NOT NULL DEFAULT 1.00,
    CONSTRAINT uq_role_skill UNIQUE (job_role_id, skill_id),
    CONSTRAINT fk_rsr_role FOREIGN KEY (job_role_id)
        REFERENCES job_roles (id) ON DELETE CASCADE,
    CONSTRAINT fk_rsr_skill FOREIGN KEY (skill_id)
        REFERENCES skills (id) ON DELETE CASCADE,
    CONSTRAINT ck_rsr_importance CHECK (importance IN ('CORE', 'SECONDARY', 'NICE_TO_HAVE')),
    CONSTRAINT ck_rsr_proficiency CHECK (min_proficiency IN ('BEGINNER', 'INTERMEDIATE', 'ADVANCED', 'EXPERT')),
    CONSTRAINT ck_rsr_experience_range CHECK (
        max_experience_months IS NULL OR max_experience_months >= min_experience_months
    )
);

CREATE INDEX ix_rsr_skill ON role_skill_requirements (skill_id);

-- --------------------------------------------------------------------------
-- experience_bands
-- ---------------------------------------------------------------------------
-- Boundary rule (documented in docs/database-design.md): a band covers
--   min_months <= total_months < max_months
-- i.e. the lower bound is INCLUSIVE and the upper bound is EXCLUSIVE, so the
-- spec's "more than 3 to 6 years" ranges never overlap. max_months NULL means
-- open-ended. Bands are configurable business rules, and administrators may
-- add a sub-1-year graduate/fresher track without disturbing the defaults.
-- --------------------------------------------------------------------------
CREATE TABLE experience_bands (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code            VARCHAR(60)  NOT NULL,
    name            VARCHAR(150) NOT NULL,
    seniority_label VARCHAR(120) NOT NULL,
    description     VARCHAR(1000),
    min_months      INTEGER      NOT NULL,
    max_months      INTEGER,
    display_order   INTEGER      NOT NULL DEFAULT 0,
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_experience_bands_code UNIQUE (code),
    CONSTRAINT ck_experience_bands_min CHECK (min_months >= 0),
    CONSTRAINT ck_experience_bands_range CHECK (max_months IS NULL OR max_months > min_months)
);

CREATE INDEX ix_experience_bands_order ON experience_bands (display_order);
