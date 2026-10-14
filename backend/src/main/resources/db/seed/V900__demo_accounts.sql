-- ===========================================================================
-- V900: DEVELOPMENT DEMO ACCOUNTS - NOT APPLIED IN PRODUCTION
-- ---------------------------------------------------------------------------
-- This file lives in classpath:db/seed, a Flyway location that only the dev
-- and docker profiles include (see application-dev.yml and
-- application-docker.yml). The prod profile lists classpath:db/migration
-- alone, so these accounts can never reach a production database by accident.
--
-- The passwords below are published in docs/getting-started.md and in this
-- comment. They are therefore PUBLIC CREDENTIALS and must be treated as such:
-- any environment reachable from outside a developer's laptop must not run
-- with the dev or docker profile.
--
--   admin@nextroundprep.dev      DevAdmin!2026       ROLE_ADMIN
--   manager@nextroundprep.dev    DevManager!2026     ROLE_ORG_MANAGER
--   recruiter@nextroundprep.dev  DevRecruiter!2026   ROLE_RECRUITER
--   candidate@nextroundprep.dev  DevCandidate!2026   ROLE_CANDIDATE
--
-- Hashes are BCrypt cost 12, matching SecurityConfig.passwordEncoder(). They
-- were generated with that exact encoder rather than copied from elsewhere,
-- because a cost mismatch would still authenticate and would silently weaken
-- the demo away from the production setting.
--
-- The .dev TLD is reserved and HSTS-preloaded, so none of these addresses can
-- resolve to a real mailbox that someone might mistake for a live account.
--
-- Idempotent throughout: re-running against a database where a developer has
-- already changed the demo password must not reset it.
-- ===========================================================================

-- --------------------------------------------------------------------------
-- Demo organisation
-- --------------------------------------------------------------------------
-- Recruiter visibility is organisation-scoped (spec 16), so a demo recruiter
-- with no organisation would see nothing and look broken. The manager,
-- recruiter and candidate all belong to this one organisation so the
-- recruiter queue has something in it on first boot.
INSERT INTO organizations (name, slug, status)
VALUES ('Northwind Technology Services', 'northwind-demo', 'ACTIVE')
ON CONFLICT (slug) DO NOTHING;

-- --------------------------------------------------------------------------
-- Demo users
-- --------------------------------------------------------------------------
-- email_verified is TRUE: the demo is about the product, not about finding
-- the verification link in a dev mail sink.
--
-- The admin deliberately has NO organisation. Platform administration is
-- cross-organisation (spec 16), and giving the admin a home organisation is
-- the easiest way to write an authorisation bug that only shows up when a
-- second organisation exists.
INSERT INTO users (email, password_hash, full_name, status, email_verified, organization_id)
SELECT v.email, v.password_hash, v.full_name, 'ACTIVE', TRUE,
       (SELECT o.id FROM organizations o WHERE o.slug = v.org_slug)
FROM (VALUES
    ('admin@nextroundprep.dev',
     '$2a$12$LlZwNs1.t0B0qn4QI14hFepT07gA5wEIXWw1IhpJP.aofjOftU1dq',
     'Dev Administrator', NULL),
    ('manager@nextroundprep.dev',
     '$2a$12$fNF.d5KRTa0bXP3U3kDc7.LViUAdvWhtavfCa6gD.AApSI8fGivRi',
     'Priya Raghavan', 'northwind-demo'),
    ('recruiter@nextroundprep.dev',
     '$2a$12$VlizDGFh2XQVrXF1RlfEluWqaHRFARzIhmSGCoHnx2iJyaLSlRQdq',
     'Daniel Okafor', 'northwind-demo'),
    ('candidate@nextroundprep.dev',
     '$2a$12$h7vIu8xpPhKmhHKpc.G9DuW1RuEF1d4iAZJhor7r3UuqGolswAaRW',
     'Asha Menon', 'northwind-demo')
) AS v (email, password_hash, full_name, org_slug)
WHERE NOT EXISTS (
    -- Matches the uq_users_email_lower functional index rather than a plain
    -- equality, so this agrees with how the application looks accounts up.
    SELECT 1 FROM users u WHERE lower(u.email) = lower(v.email)
);

-- --------------------------------------------------------------------------
-- Role grants
-- --------------------------------------------------------------------------
-- One role each. A single account holding every role is the fastest way to
-- miss an authorisation bug, and the recruiter account in particular exists
-- to demonstrate the rule in V11: a recruiter can read but cannot author
-- questions.
INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id
FROM (VALUES
    ('admin@nextroundprep.dev',     'ROLE_ADMIN'),
    ('manager@nextroundprep.dev',   'ROLE_ORG_MANAGER'),
    ('recruiter@nextroundprep.dev', 'ROLE_RECRUITER'),
    ('candidate@nextroundprep.dev', 'ROLE_CANDIDATE')
) AS v (email, role_code)
JOIN users u ON lower(u.email) = lower(v.email)
JOIN roles r ON r.code = v.role_code
ON CONFLICT (user_id, role_id) DO NOTHING;

-- --------------------------------------------------------------------------
-- Organisation membership
-- --------------------------------------------------------------------------
INSERT INTO organization_members (organization_id, user_id, role_in_org)
SELECT o.id, u.id, v.role_in_org
FROM (VALUES
    ('manager@nextroundprep.dev',   'OWNER'),
    ('recruiter@nextroundprep.dev', 'MEMBER'),
    ('candidate@nextroundprep.dev', 'MEMBER')
) AS v (email, role_in_org)
JOIN users u ON lower(u.email) = lower(v.email)
JOIN organizations o ON o.slug = 'northwind-demo'
ON CONFLICT (organization_id, user_id) DO NOTHING;

-- --------------------------------------------------------------------------
-- Candidate profile
-- --------------------------------------------------------------------------
-- Five years and three months, which lands inside the ASSOCIATE_CONSULTANT
-- band [36, 72) rather than on either boundary. A demo fixture sitting
-- exactly on a seam would make a genuine off-by-one in band selection look
-- like correct behaviour.
--
-- total_experience_months is written explicitly because the column is
-- maintained by the entity lifecycle, not by a database generated column
-- (see the note in V3), and nothing here goes through the entity.
INSERT INTO candidate_profiles (
    user_id, headline, bio, target_job_role_id,
    experience_years, experience_months, total_experience_months,
    target_seniority, preferred_language, target_company, industry, location,
    onboarding_completed)
SELECT u.id,
       'Backend engineer moving into platform work',
       'Five years on Java and Spring Boot services, most recently on the '
       || 'payments side. Preparing for backend and platform interviews.',
       (SELECT r.id FROM job_roles r WHERE r.code = 'BACKEND_DEVELOPER'),
       5, 3, 63,
       'Associate Consultant', 'JAVA', 'Northwind Technology Services',
       'Financial Services', 'Bengaluru, India',
       TRUE
FROM users u
WHERE lower(u.email) = lower('candidate@nextroundprep.dev')
  AND NOT EXISTS (SELECT 1 FROM candidate_profiles p WHERE p.user_id = u.id);
