CREATE TABLE outbox_events (
    id            UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    aggregateid   VARCHAR(255) NOT NULL,
    aggregatetype VARCHAR(255) NOT NULL DEFAULT 'notification',
    payload_type  VARCHAR(255) NOT NULL,
    payload       JSONB NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_outbox_created ON outbox_events (created_at);

CREATE PUBLICATION dbz_notification_outbox_pub FOR TABLE outbox_events;
