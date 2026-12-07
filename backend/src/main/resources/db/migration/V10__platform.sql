-- ===========================================================================
-- V10: Platform tables - audit events and application settings
-- ===========================================================================

-- --------------------------------------------------------------------------
-- audit_events
-- ---------------------------------------------------------------------------
-- Append-only record of sensitive actions (spec 16). `actor_email` is
-- denormalised so the trail survives user deletion. `details_json` must never
-- contain passwords, tokens, API keys, hidden test cases or answer keys - the
-- AuditService redacts a deny-list of keys before persisting.
-- --------------------------------------------------------------------------
CREATE TABLE audit_events (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_user_id  UUID,
    actor_email    VARCHAR(255),
    event_type     VARCHAR(80)  NOT NULL,
    resource_type  VARCHAR(80),
    resource_id    VARCHAR(100),
    outcome        VARCHAR(20)  NOT NULL DEFAULT 'SUCCESS',
    ip_address     VARCHAR(64),
    user_agent     VARCHAR(400),
    details_json   TEXT,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT fk_audit_events_actor FOREIGN KEY (actor_user_id)
        REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT ck_audit_events_outcome CHECK (outcome IN ('SUCCESS', 'FAILURE', 'DENIED'))
);

CREATE INDEX ix_audit_events_created ON audit_events (created_at DESC);
CREATE INDEX ix_audit_events_actor ON audit_events (actor_user_id);
CREATE INDEX ix_audit_events_type ON audit_events (event_type);
CREATE INDEX ix_audit_events_resource ON audit_events (resource_type, resource_id);

-- --------------------------------------------------------------------------
-- application_settings
-- ---------------------------------------------------------------------------
-- Runtime-editable configuration (scoring weights, IDE languages, retention).
-- Secrets are NEVER stored here - they come from environment variables only.
-- --------------------------------------------------------------------------
CREATE TABLE application_settings (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    setting_key    VARCHAR(120) NOT NULL,
    setting_value  TEXT,
    value_type     VARCHAR(20)  NOT NULL DEFAULT 'STRING',
    category       VARCHAR(60)  NOT NULL DEFAULT 'GENERAL',
    description    VARCHAR(1000),
    editable       BOOLEAN      NOT NULL DEFAULT TRUE,
    updated_by_user_id UUID,
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_application_settings_key UNIQUE (setting_key),
    CONSTRAINT fk_application_settings_user FOREIGN KEY (updated_by_user_id)
        REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT ck_application_settings_type CHECK (value_type IN
        ('STRING', 'INTEGER', 'DECIMAL', 'BOOLEAN', 'JSON'))
);

CREATE INDEX ix_application_settings_category ON application_settings (category);
