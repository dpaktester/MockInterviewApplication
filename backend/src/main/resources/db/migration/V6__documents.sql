-- ===========================================================================
-- V6: Optional candidate documents - resumes and job descriptions
-- ---------------------------------------------------------------------------
-- Resume and job-description upload are ALWAYS OPTIONAL (spec 7). Interview
-- generation falls back to the candidate's selected role, skills and
-- experience when neither document exists or when parsing fails.
--
-- Extracted text is treated as UNTRUSTED CONTENT: it is never interpolated
-- into an AI prompt as instructions and never executed. See
-- docs/architecture.md "Untrusted content handling".
-- ===========================================================================

CREATE TABLE resumes (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    candidate_user_id  UUID         NOT NULL,
    original_filename  VARCHAR(300) NOT NULL,
    content_type       VARCHAR(150) NOT NULL,
    size_bytes         BIGINT       NOT NULL,
    storage_path       VARCHAR(500) NOT NULL,
    sha256             VARCHAR(64)  NOT NULL,
    parse_status       VARCHAR(30)  NOT NULL DEFAULT 'PENDING',
    parse_error        VARCHAR(2000),
    extracted_text     TEXT,
    detected_experience_months INTEGER,
    parsed_at          TIMESTAMPTZ,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT fk_resumes_user FOREIGN KEY (candidate_user_id)
        REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_resumes_parse_status CHECK (parse_status IN
        ('PENDING', 'PROCESSING', 'COMPLETED', 'FAILED', 'UNSUPPORTED')),
    CONSTRAINT ck_resumes_size CHECK (size_bytes > 0)
);

CREATE INDEX ix_resumes_user ON resumes (candidate_user_id, created_at DESC);

-- Extracted skills are PROPOSALS the candidate confirms or edits before the
-- interview is generated (spec 7). `confirmed` drives that workflow.
CREATE TABLE parsed_resume_skills (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    resume_id        UUID         NOT NULL,
    skill_id         UUID,
    raw_label        VARCHAR(200) NOT NULL,
    confidence       NUMERIC(4, 3) NOT NULL DEFAULT 0.500,
    evidence_snippet VARCHAR(1000),
    confirmed        BOOLEAN      NOT NULL DEFAULT FALSE,
    rejected         BOOLEAN      NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_parsed_resume_skills_resume FOREIGN KEY (resume_id)
        REFERENCES resumes (id) ON DELETE CASCADE,
    CONSTRAINT fk_parsed_resume_skills_skill FOREIGN KEY (skill_id)
        REFERENCES skills (id) ON DELETE SET NULL,
    CONSTRAINT ck_parsed_resume_skills_confidence CHECK (confidence BETWEEN 0 AND 1)
);

CREATE INDEX ix_parsed_resume_skills_resume ON parsed_resume_skills (resume_id);

-- --------------------------------------------------------------------------
-- job_descriptions
-- --------------------------------------------------------------------------
CREATE TABLE job_descriptions (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_user_id     UUID         NOT NULL,
    organization_id   UUID,
    title             VARCHAR(250) NOT NULL,
    company           VARCHAR(200),
    source_type       VARCHAR(20)  NOT NULL DEFAULT 'TEXT',
    original_filename VARCHAR(300),
    content_type      VARCHAR(150),
    size_bytes        BIGINT,
    storage_path      VARCHAR(500),
    raw_text          TEXT         NOT NULL,
    parse_status      VARCHAR(30)  NOT NULL DEFAULT 'PENDING',
    parse_error       VARCHAR(2000),
    job_role_id       UUID,
    min_experience_months INTEGER,
    max_experience_months INTEGER,
    shared            BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT fk_job_descriptions_owner FOREIGN KEY (owner_user_id)
        REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_job_descriptions_org FOREIGN KEY (organization_id)
        REFERENCES organizations (id) ON DELETE SET NULL,
    CONSTRAINT fk_job_descriptions_role FOREIGN KEY (job_role_id)
        REFERENCES job_roles (id) ON DELETE SET NULL,
    CONSTRAINT ck_job_descriptions_source CHECK (source_type IN ('TEXT', 'PDF', 'DOCX')),
    CONSTRAINT ck_job_descriptions_parse_status CHECK (parse_status IN
        ('PENDING', 'PROCESSING', 'COMPLETED', 'FAILED', 'UNSUPPORTED'))
);

CREATE INDEX ix_job_descriptions_owner ON job_descriptions (owner_user_id, created_at DESC);
CREATE INDEX ix_job_descriptions_org ON job_descriptions (organization_id);

CREATE TABLE job_description_skills (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    job_description_id  UUID         NOT NULL,
    skill_id            UUID,
    raw_label           VARCHAR(200) NOT NULL,
    importance          VARCHAR(20)  NOT NULL DEFAULT 'CORE',
    confidence          NUMERIC(4, 3) NOT NULL DEFAULT 0.500,
    confirmed           BOOLEAN      NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_jd_skills_jd FOREIGN KEY (job_description_id)
        REFERENCES job_descriptions (id) ON DELETE CASCADE,
    CONSTRAINT fk_jd_skills_skill FOREIGN KEY (skill_id)
        REFERENCES skills (id) ON DELETE SET NULL,
    CONSTRAINT ck_jd_skills_importance CHECK (importance IN ('CORE', 'SECONDARY', 'NICE_TO_HAVE')),
    CONSTRAINT ck_jd_skills_confidence CHECK (confidence BETWEEN 0 AND 1)
);

CREATE INDEX ix_jd_skills_jd ON job_description_skills (job_description_id);
