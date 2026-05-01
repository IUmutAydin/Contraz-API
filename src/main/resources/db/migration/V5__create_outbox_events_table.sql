CREATE TABLE IF NOT EXISTS outbox_events (
    event_id       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    aggregate_type aggregate_type NOT NULL,
    aggregate_id   VARCHAR(50)    NOT NULL,
    event_type     event_type     NOT NULL,
    payload        JSONB          NOT NULL,
    created_at     TIMESTAMPTZ    NOT NULL DEFAULT now(),
    processed      BOOLEAN        NOT NULL DEFAULT false,
    processed_at   TIMESTAMPTZ
);
