CREATE TABLE outbox_events (
    id UUID PRIMARY KEY,
    aggregateid VARCHAR(255) NOT NULL,
    aggregatetype VARCHAR(255) NOT NULL,
    payload_type VARCHAR(255) NOT NULL,
    payload JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_outbox_created_at
    ON outbox_events (created_at);

CREATE PUBLICATION dbz_file_outbox_pub FOR TABLE outbox_events;
