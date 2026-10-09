CREATE TABLE outbox_events (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    aggregateid VARCHAR(255) NOT NULL,
    aggregatetype VARCHAR(255) NOT NULL DEFAULT 'user',
    payload_type VARCHAR(255) NOT NULL,
    payload JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_outbox_created
    ON outbox_events (created_at);

CREATE PUBLICATION dbz_user_outbox_pub FOR TABLE outbox_events;

CREATE TABLE follow_relations (
    id SERIAL PRIMARY KEY,
    follower_user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    followed_user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT chk_follow_relation_not_self CHECK (follower_user_id <> followed_user_id)
);

CREATE UNIQUE INDEX uq_follow_relations_users
    ON follow_relations (follower_user_id, followed_user_id);

CREATE INDEX idx_follow_relations_follower_active
    ON follow_relations (follower_user_id)
    WHERE deleted = FALSE;

CREATE INDEX idx_follow_relations_followed_active
    ON follow_relations (followed_user_id)
    WHERE deleted = FALSE;

CREATE TABLE block_relations (
    id SERIAL PRIMARY KEY,
    blocker_user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    blocked_user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT chk_block_relation_not_self CHECK (blocker_user_id <> blocked_user_id)
);

CREATE UNIQUE INDEX uq_block_relations_users
    ON block_relations (blocker_user_id, blocked_user_id);

CREATE INDEX idx_block_relations_blocker_active
    ON block_relations (blocker_user_id)
    WHERE deleted = FALSE;

CREATE INDEX idx_block_relations_blocked_active
    ON block_relations (blocked_user_id)
    WHERE deleted = FALSE;
