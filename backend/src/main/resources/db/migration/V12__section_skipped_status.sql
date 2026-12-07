-- ===========================================================================
-- V12: Allow a session section to be recorded as SKIPPED
-- ---------------------------------------------------------------------------
-- When the question bank holds nothing for one of the requested assessment
-- types, the interview still runs with the sections that could be filled and
-- the empty one is marked SKIPPED rather than silently presented with zero
-- questions (spec section 10: never generate an interview with zero valid
-- questions without a useful error).
-- ===========================================================================

ALTER TABLE assessment_session_sections
    DROP CONSTRAINT ck_session_sections_status;

ALTER TABLE assessment_session_sections
    ADD CONSTRAINT ck_session_sections_status CHECK (status IN
        ('NOT_STARTED', 'IN_PROGRESS', 'COMPLETED', 'SKIPPED'));
