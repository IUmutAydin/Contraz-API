CREATE TABLE outbox_events (
    id            UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    aggregateid   VARCHAR(255) NOT NULL,
    aggregatetype VARCHAR(255) NOT NULL DEFAULT 'debate',
    payload_type  VARCHAR(255) NOT NULL,
    payload       JSONB NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_outbox_created ON outbox_events (created_at);

CREATE PUBLICATION IF NOT EXISTS dbz_debate_outbox_pub FOR TABLE outbox_events;
