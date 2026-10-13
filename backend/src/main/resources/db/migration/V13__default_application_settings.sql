-- ---------------------------------------------------------------------------
-- Default runtime configuration.
--
-- Every value here is non-secret by construction: credentials and API keys
-- come from environment variables, never from this table (see V10). The rows
-- exist so the administrator settings screen has something to show on a fresh
-- install, and so application code can read a value without a hard-coded
-- fallback scattered through the services.
--
-- Rows marked editable = FALSE are visible but refused by the update endpoint:
-- they describe decisions the running code depends on and that an operator
-- should change by deploying, not by typing into a form.
-- ---------------------------------------------------------------------------

INSERT INTO application_settings (setting_key, setting_value, value_type, category, description, editable)
VALUES
    ('assessment.default.question.count', '20', 'INTEGER', 'ASSESSMENT',
     'Number of questions used when a wizard run does not specify a length.', TRUE),
    ('assessment.default.duration.minutes', '60', 'INTEGER', 'ASSESSMENT',
     'Default overall time limit, in minutes, for a generated assessment.', TRUE),
    ('assessment.max.duration.minutes', '240', 'INTEGER', 'ASSESSMENT',
     'Upper bound a candidate or recruiter may request for a single sitting.', TRUE),
    ('assessment.autosave.seconds', '20', 'INTEGER', 'ASSESSMENT',
     'How often the interview runner persists an in-progress answer.', TRUE),

    ('scoring.weight.technical', '0.40', 'DECIMAL', 'SCORING',
     'Default weight of the technical section in the overall score.', TRUE),
    ('scoring.weight.coding', '0.35', 'DECIMAL', 'SCORING',
     'Default weight of the coding section in the overall score.', TRUE),
    ('scoring.weight.behavioral', '0.25', 'DECIMAL', 'SCORING',
     'Default weight of the behavioral section in the overall score.', TRUE),
    ('scoring.readiness.threshold.ready', '70', 'INTEGER', 'SCORING',
     'Overall percentage at or above which a candidate is reported as READY.', TRUE),
    ('scoring.readiness.threshold.strong', '85', 'INTEGER', 'SCORING',
     'Overall percentage at or above which a candidate is reported as STRONG.', TRUE),

    ('coding.languages.enabled', '["java","python","javascript","typescript","csharp","go","cpp","sql"]',
     'JSON', 'CODING', 'Languages offered in the browser IDE language selector.', TRUE),
    ('coding.execution.timeout.seconds', '10', 'INTEGER', 'CODING',
     'Wall-clock limit applied to a single sandboxed run.', TRUE),
    ('coding.execution.memory.mb', '256', 'INTEGER', 'CODING',
     'Memory ceiling applied to a single sandboxed run.', TRUE),
    ('coding.execution.enabled', 'true', 'BOOLEAN', 'CODING',
     'When false the IDE still accepts submissions but does not run them.', TRUE),

    ('question.review.required.for.candidate.authored', 'true', 'BOOLEAN', 'QUESTION_BANK',
     'Candidate-authored questions must be approved before they can be served.', FALSE),
    ('question.duplicate.detection.enabled', 'true', 'BOOLEAN', 'QUESTION_BANK',
     'Reject new questions whose normalized text already exists in the bank.', TRUE),
    ('question.import.max.rows', '2000', 'INTEGER', 'QUESTION_BANK',
     'Largest bulk import accepted in a single upload.', TRUE),

    ('retention.audit.days', '365', 'INTEGER', 'RETENTION',
     'How long audit events are kept before an operator may purge them.', TRUE),
    ('retention.completed.session.days', '730', 'INTEGER', 'RETENTION',
     'How long completed assessment sessions and their answers are kept.', TRUE),
    ('retention.resume.days', '365', 'INTEGER', 'RETENTION',
     'How long an uploaded resume is kept after its last use.', TRUE),

    ('security.max.failed.login.attempts', '5', 'INTEGER', 'SECURITY',
     'Failed sign-ins before an account is temporarily locked.', FALSE),
    ('security.lockout.minutes', '15', 'INTEGER', 'SECURITY',
     'Duration of the temporary lockout.', FALSE),

    ('platform.name', 'Next Round Prep', 'STRING', 'GENERAL',
     'Display name used in page titles and exported reports.', TRUE),
    ('platform.support.email', 'support@nextroundprep.dev', 'STRING', 'GENERAL',
     'Contact address shown to candidates who need help.', TRUE),
    ('platform.practice.disclaimer',
     'Next Round Prep is an interview practice tool. Scores are an indication of preparedness, not a hiring decision or a guarantee of any outcome.',
     'STRING', 'GENERAL',
     'Wording appended to every result view and exported report.', FALSE);
