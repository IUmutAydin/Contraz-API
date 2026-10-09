CREATE TABLE outbox_events (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    aggregateid VARCHAR(255) NOT NULL,
    aggregatetype VARCHAR(255) NOT NULL DEFAULT 'debate',
    payload_type VARCHAR(255) NOT NULL,
    payload JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_outbox_created
    ON outbox_events (created_at);

CREATE PUBLICATION dbz_debate_outbox_pub FOR TABLE outbox_events;

INSERT INTO tags (name, usage_count, created_at)
VALUES
    ('Technology', 0, NOW()),
    ('AI', 0, NOW()),
    ('Crypto', 0, NOW()),
    ('Science', 0, NOW()),
    ('Climate Change', 0, NOW()),
    ('Politics', 0, NOW()),
    ('Democracy', 0, NOW()),
    ('Geopolitics', 0, NOW()),
    ('Philosophy', 0, NOW()),
    ('Ethics', 0, NOW()),
    ('Religion', 0, NOW()),
    ('Economy', 0, NOW()),
    ('Markets', 0, NOW()),
    ('Society', 0, NOW()),
    ('Culture', 0, NOW()),
    ('Law', 0, NOW()),
    ('Education', 0, NOW()),
    ('Health', 0, NOW()),
    ('Mental Health', 0, NOW()),
    ('Sports', 0, NOW()),
    ('Football', 0, NOW()),
    ('Entertainment', 0, NOW()),
    ('Cinema', 0, NOW()),
    ('History', 0, NOW()) ON CONFLICT (name) DO NOTHING;
