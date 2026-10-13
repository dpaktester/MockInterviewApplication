-- ===========================================================================
-- V11: Reference data - the four platform roles.
-- ---------------------------------------------------------------------------
-- These rows are reference data, not demo data, so they live in the main
-- migration set rather than in db/seed: registration assigns ROLE_CANDIDATE
-- and simply cannot work without them, in production as much as in dev.
--
-- The descriptions record the authorisation rule the specification calls for,
-- including the explicit requirement that everyone EXCEPT the recruiter /
-- interviewer may author questions. The enforcement lives in
-- RoleCode.canAuthorQuestions(); this is documentation for whoever reads the
-- database first.
--
-- Written as insert-if-absent so the migration is safe on a database that was
-- seeded by hand before this file existed.
-- ===========================================================================

INSERT INTO roles (code, name, description)
SELECT 'ROLE_CANDIDATE',
       'Candidate',
       'Takes assessments, manages their own profile, and may author questions '
       || 'which enter the bank as PENDING_REVIEW and require approval.'
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE code = 'ROLE_CANDIDATE');

INSERT INTO roles (code, name, description)
SELECT 'ROLE_RECRUITER',
       'Recruiter / Interviewer',
       'Configures interviews, reviews candidate results and reports. '
       || 'May NOT author or import questions.'
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE code = 'ROLE_RECRUITER');

INSERT INTO roles (code, name, description)
SELECT 'ROLE_ADMIN',
       'Administrator',
       'Full platform administration: taxonomy, accounts, settings, audit. '
       || 'May author and import questions and publish them directly.'
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE code = 'ROLE_ADMIN');

INSERT INTO roles (code, name, description)
SELECT 'ROLE_ORG_MANAGER',
       'Organisation Manager',
       'Administers a single organisation: its members, interview '
       || 'configurations and reports. Scoped to that organisation only.'
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE code = 'ROLE_ORG_MANAGER');
