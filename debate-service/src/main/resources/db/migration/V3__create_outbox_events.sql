CREATE TABLE outbox_events (
    event_id   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    debate_id  INTEGER        NOT NULL,
    event_type event_type     NOT NULL,
    payload    JSONB          NOT NULL,
    created_at TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    processed  BOOLEAN        NOT NULL DEFAULT FALSE,
    processed_at TIMESTAMPTZ
);

CREATE INDEX idx_outbox_unprocessed ON outbox_events (created_at) WHERE processed = FALSE;
