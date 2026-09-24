CREATE TYPE moderation_target_type AS ENUM (
    'PROFILE', 'PROFILE_PICTURE', 'CLUB', 'CLUB_BANNER',
    'DEBATE', 'CHAT', 'ARGUMENT'
);

CREATE TYPE moderation_report_status AS ENUM (
    'IN_REVIEW', 'ACTIONED', 'DISMISSED'
);

CREATE TYPE moderation_action_decision AS ENUM (
    'WARNING', 'TEMP_BAN', 'PERMANENT_BAN'
);

CREATE TABLE moderation_reports (
    id                SERIAL PRIMARY KEY,
    source_request_id UUID NOT NULL UNIQUE,
    reporter_user_id  INTEGER NOT NULL,
    target_type       moderation_target_type NOT NULL,
    target_id         VARCHAR(120) NOT NULL,
    target_user_id    INTEGER NOT NULL,
    reason_code       VARCHAR(32) NOT NULL,
    description       VARCHAR(1000),
    evidence          JSONB NOT NULL DEFAULT '{}'::jsonb,
    status            moderation_report_status NOT NULL DEFAULT 'IN_REVIEW',
    created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ,
    deleted           BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE INDEX idx_moderation_reports_status_created
    ON moderation_reports (status, created_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX idx_moderation_reports_target
    ON moderation_reports (target_type, target_id)
    WHERE deleted = FALSE;

CREATE TABLE moderation_content_actions (
    id                  SERIAL PRIMARY KEY,
    report_id           INTEGER REFERENCES moderation_reports(id),
    target_user_id      INTEGER,
    reason_code         VARCHAR(32),
    note                VARCHAR(1000),
    admin_user_id       INTEGER NOT NULL,
    updated_by_admin_id INTEGER,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ,
    deleted             BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE UNIQUE INDEX uq_moderation_content_actions_report
    ON moderation_content_actions (report_id)
    WHERE report_id IS NOT NULL AND deleted = FALSE;

CREATE INDEX idx_moderation_content_actions_target_user
    ON moderation_content_actions (target_user_id)
    WHERE deleted = FALSE;

CREATE TABLE moderation_user_actions (
    id                  SERIAL PRIMARY KEY,
    report_id           INTEGER REFERENCES moderation_reports(id),
    decision            moderation_action_decision NOT NULL,
    target_user_id      INTEGER NOT NULL,
    ends_at             TIMESTAMPTZ,
    reason_code         VARCHAR(32),
    note                VARCHAR(1000),
    admin_user_id       INTEGER NOT NULL,
    updated_by_admin_id INTEGER,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ,
    deleted             BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT chk_moderation_user_action_duration CHECK (
        (decision = 'TEMP_BAN' AND ends_at IS NOT NULL)
        OR (decision IN ('WARNING', 'PERMANENT_BAN') AND ends_at IS NULL)
    )
);

CREATE UNIQUE INDEX uq_moderation_user_actions_report
    ON moderation_user_actions (report_id)
    WHERE report_id IS NOT NULL AND deleted = FALSE;

CREATE INDEX idx_moderation_user_actions_target_user
    ON moderation_user_actions (target_user_id, decision)
    WHERE deleted = FALSE;
