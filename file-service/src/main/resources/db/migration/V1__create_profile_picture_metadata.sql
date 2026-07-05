CREATE TYPE file_status AS ENUM ('PENDING', 'COMPLETED', 'FAILED', 'DELETED');

CREATE TABLE profile_picture_metadata (
    id              SERIAL PRIMARY KEY,
    user_id         INTEGER NOT NULL,
    original_name   VARCHAR(255) NOT NULL,
    object_key      VARCHAR(512) NOT NULL UNIQUE,
    content_type    VARCHAR(128) NOT NULL,
    size_bytes      BIGINT NOT NULL,
    status          file_status NOT NULL DEFAULT 'PENDING',
    deleted         BOOLEAN NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ,
    expires_at      TIMESTAMPTZ
);

CREATE INDEX idx_pp_metadata_user ON profile_picture_metadata(user_id, deleted, created_at DESC);
CREATE INDEX idx_pp_metadata_pending_cleanup ON profile_picture_metadata(status, expires_at) WHERE status = 'PENDING';

CREATE TABLE outbox_events (
    id              UUID PRIMARY KEY,
    aggregateid     VARCHAR(255) NOT NULL,
    aggregatetype   VARCHAR(255) NOT NULL,
    payload_type    VARCHAR(255) NOT NULL,
    payload         JSONB NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_outbox_created_at ON outbox_events(created_at);

CREATE PUBLICATION dbz_file_outbox_pub FOR TABLE outbox_events;
