-- ===========================================================================
-- V903: DEVELOPMENT SAMPLE ASSESSMENT TEMPLATES - NOT APPLIED IN PRODUCTION
-- ---------------------------------------------------------------------------
-- Six worked examples of the shapes spec 9 describes, so an administrator can
-- see what a sensible template looks like before writing one, and so the
-- template picker in the wizard is not an empty dropdown on first boot.
--
-- These are global templates: organization_id is NULL, which makes them
-- visible to every organization rather than only to the demo one. A template
-- scoped to the demo org would disappear the moment someone signed up
-- properly, which is the opposite of a useful example.
--
-- ---------------------------------------------------------------------------
-- An honest note about two columns
-- ---------------------------------------------------------------------------
-- assessment_sections.difficulty_distribution_json and skill_filter_json are
-- persisted and returned, but the selection engine does not read them yet: it
-- derives difficulty and skill mix from the candidate's experience band and
-- the wizard's own inputs. They are populated here with the intended shape so
-- the format is pinned by an example rather than invented later, but no
-- behaviour currently depends on them. Treating them as live configuration
-- would be wrong.
--
-- ---------------------------------------------------------------------------
-- Weights
-- ---------------------------------------------------------------------------
-- The three weights are percentages of the final score and are normalised at
-- scoring time, so they do not have to total 100 - but every template here
-- does total 100, because a reader comparing two templates should not have to
-- normalise them mentally. Each split is a claim about the role: a DBA is
-- assessed mostly on what they can write, a Business Analyst mostly on how
-- they reason and communicate, and a support engineer in between.
-- ===========================================================================

INSERT INTO assessment_templates (
    name, description, job_role_id, organization_id, total_duration_minutes,
    objective_weight, coding_weight, behavioral_weight, adaptive,
    negative_marking, negative_marking_factor, allow_review,
    allow_question_reuse, active, created_by_user_id)
SELECT v.name, v.description, r.id, NULL, v.duration,
       v.objective_weight, v.coding_weight, v.behavioral_weight, v.adaptive,
       v.negative_marking, 0.250, TRUE, FALSE, TRUE, a.id
FROM (VALUES

('Backend Developer - Standard Screen',
 'A 90 minute first-round screen for a backend developer. Weighted towards code because the role is judged on what the candidate can build, with enough objective coverage to catch gaps in fundamentals that an interview would miss.',
 'BACKEND_DEVELOPER', 90, 30.00, 50.00, 20.00, FALSE, FALSE),

('Automation Test Engineer - Standard Screen',
 'A 90 minute screen for an automation engineer. Coding still leads, but the objective section carries more weight than for a developer because framework design, locator strategy and flake diagnosis are judged as much on knowledge as on code written under time pressure.',
 'AUTOMATION_TEST_ENGINEER', 90, 40.00, 40.00, 20.00, FALSE, FALSE),

('Frontend Developer - Adaptive Screen',
 'A 75 minute adaptive screen. Difficulty follows the candidate''s answers, so a strong candidate reaches harder material instead of spending the hour confirming what the first five questions already showed.',
 'FRONTEND_DEVELOPER', 75, 35.00, 45.00, 20.00, TRUE, FALSE),

('Database Administrator - Deep Dive',
 'A 120 minute deep dive. Almost all of the score comes from queries actually written and from judgement about indexing, isolation and recovery. Negative marking is enabled: a DBA guessing at an isolation level is a worse outcome than a DBA saying they do not know.',
 'DBA', 120, 35.00, 50.00, 15.00, FALSE, TRUE),

('Business Analyst - Standard Screen',
 'A 60 minute screen with no coding section at all. The weights are deliberately lopsided towards behavioral and situational work, because elicitation, ambiguity and stakeholder handling are the job, and an analyst who cannot write SQL is common and employable.',
 'BUSINESS_ANALYST', 60, 45.00, 0.00, 55.00, FALSE, FALSE),

('Application Support Engineer - Standard Screen',
 'A 75 minute screen built around triage. Enough coding to confirm the candidate can read a stack trace and write a diagnostic query, with real weight on the behavioral section because the role is customer-facing under pressure.',
 'APPLICATION_SUPPORT_ENGINEER', 75, 40.00, 25.00, 35.00, FALSE, FALSE)

) AS v (name, description, role_code, duration, objective_weight,
        coding_weight, behavioral_weight, adaptive, negative_marking)
JOIN job_roles r ON r.code = v.role_code
CROSS JOIN LATERAL (
    SELECT u.id FROM users u WHERE lower(u.email) = 'admin@nextroundprep.dev'
) AS a (id)
WHERE NOT EXISTS (
    SELECT 1 FROM assessment_templates t WHERE t.name = v.name
);

-- ---------------------------------------------------------------------------
-- Sections
-- ---------------------------------------------------------------------------
-- Section durations sum to the template duration in every case. They are not
-- enforced to, and a template whose sections overrun its own clock is a
-- configuration error the engine will not catch, so the examples should not
-- demonstrate one.
--
-- Section weight is relative within the section's type, not across types -
-- the cross-type split is the template's three percentages above.
INSERT INTO assessment_sections (
    template_id, section_type, title, display_order, question_count,
    duration_minutes, weight, difficulty_distribution_json, skill_filter_json)
SELECT t.id, v.section_type, v.title, v.display_order, v.question_count,
       v.duration_minutes, 1.00, v.difficulty_json, v.skill_json
FROM (VALUES

-- Backend Developer - 25 + 40 + 25 = 90
('Backend Developer - Standard Screen', 'OBJECTIVE', 'Language and Framework Fundamentals', 10, 15, 25,
 '{"EASY":30,"MEDIUM":50,"HARD":20}', '{"skills":["JAVA","DESIGN_PATTERNS","SQL","REST_API"]}'),
('Backend Developer - Standard Screen', 'CODING', 'Implementation', 20, 2, 40,
 '{"EASY":0,"MEDIUM":70,"HARD":30}', '{"skills":["JAVA","PYTHON"]}'),
('Backend Developer - Standard Screen', 'BEHAVIORAL', 'Ownership and Collaboration', 30, 3, 25,
 '{"EASY":0,"MEDIUM":100,"HARD":0}', '{"skills":["INCIDENT_RESPONSE","CONFLICT_RESOLUTION"]}'),

-- Automation Test Engineer - 30 + 35 + 25 = 90
('Automation Test Engineer - Standard Screen', 'OBJECTIVE', 'Test Design and Framework Knowledge', 10, 18, 30,
 '{"EASY":25,"MEDIUM":55,"HARD":20}', '{"skills":["TESTING_FUNDAMENTALS","SELENIUM","PLAYWRIGHT","PAGE_OBJECT_MODEL","API_AUTOMATION"]}'),
('Automation Test Engineer - Standard Screen', 'CODING', 'Automation and Diagnosis', 20, 2, 35,
 '{"EASY":0,"MEDIUM":70,"HARD":30}', '{"skills":["PYTHON","JAVA","FLAKY_TEST_DIAGNOSIS"]}'),
('Automation Test Engineer - Standard Screen', 'BEHAVIORAL', 'Quality Advocacy', 30, 3, 25,
 '{"EASY":0,"MEDIUM":100,"HARD":0}', '{"skills":["CONFLICT_RESOLUTION","CUSTOMER_COMMUNICATION"]}'),

-- Frontend Developer - 20 + 35 + 20 = 75
('Frontend Developer - Adaptive Screen', 'OBJECTIVE', 'Component Model and Language', 10, 14, 20,
 '{"EASY":30,"MEDIUM":50,"HARD":20}', '{"skills":["JAVASCRIPT","TYPESCRIPT","REACT"]}'),
('Frontend Developer - Adaptive Screen', 'CODING', 'Build a Component', 20, 2, 35,
 '{"EASY":0,"MEDIUM":70,"HARD":30}', '{"skills":["TYPESCRIPT","JAVASCRIPT"]}'),
('Frontend Developer - Adaptive Screen', 'BEHAVIORAL', 'Working with Design and Product', 30, 3, 20,
 '{"EASY":0,"MEDIUM":100,"HARD":0}', '{"skills":["CONFLICT_RESOLUTION","CUSTOMER_COMMUNICATION"]}'),

-- DBA - 35 + 60 + 25 = 120
('Database Administrator - Deep Dive', 'OBJECTIVE', 'Design, Indexing and Isolation', 10, 20, 35,
 '{"EASY":20,"MEDIUM":45,"HARD":35}', '{"skills":["SQL","POSTGRESQL","INDEXING","NORMALIZATION","ISOLATION_LEVELS","BACKUP_RECOVERY"]}'),
('Database Administrator - Deep Dive', 'CODING', 'Query Writing', 20, 3, 60,
 '{"EASY":0,"MEDIUM":50,"HARD":50}', '{"skills":["SQL","POSTGRESQL"]}'),
('Database Administrator - Deep Dive', 'BEHAVIORAL', 'Operating Under Incident', 30, 3, 25,
 '{"EASY":0,"MEDIUM":100,"HARD":0}', '{"skills":["INCIDENT_RESPONSE","INCIDENT_DIAGNOSIS"]}'),

-- Business Analyst - 25 + 35 = 60, no coding section
('Business Analyst - Standard Screen', 'OBJECTIVE', 'Requirements and Traceability', 10, 15, 25,
 '{"EASY":35,"MEDIUM":50,"HARD":15}', '{"skills":["REQUIREMENTS_GATHERING","USER_STORIES","TRACEABILITY_MATRICES"]}'),
('Business Analyst - Standard Screen', 'BEHAVIORAL', 'Elicitation and Stakeholder Handling', 20, 5, 35,
 '{"EASY":0,"MEDIUM":80,"HARD":20}', '{"skills":["REQUIREMENTS_GATHERING","CONFLICT_RESOLUTION","CUSTOMER_COMMUNICATION"]}'),

-- Application Support Engineer - 25 + 25 + 25 = 75
('Application Support Engineer - Standard Screen', 'OBJECTIVE', 'Triage and Process', 10, 15, 25,
 '{"EASY":35,"MEDIUM":50,"HARD":15}', '{"skills":["ITSM_PROCESSES","INCIDENT_DIAGNOSIS","NETWORK_TROUBLESHOOTING","SQL"]}'),
('Application Support Engineer - Standard Screen', 'CODING', 'Diagnostics', 20, 1, 25,
 '{"EASY":30,"MEDIUM":70,"HARD":0}', '{"skills":["SQL","PYTHON"]}'),
('Application Support Engineer - Standard Screen', 'BEHAVIORAL', 'Customer Handling Under Pressure', 30, 4, 25,
 '{"EASY":0,"MEDIUM":100,"HARD":0}', '{"skills":["CUSTOMER_COMMUNICATION","INCIDENT_RESPONSE","ITSM_PROCESSES"]}')

) AS v (template_name, section_type, title, display_order, question_count,
        duration_minutes, difficulty_json, skill_json)
JOIN assessment_templates t ON t.name = v.template_name
WHERE NOT EXISTS (
    SELECT 1 FROM assessment_sections s
    WHERE s.template_id = t.id AND s.title = v.title
);
