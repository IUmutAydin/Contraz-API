CREATE TABLE refresh_tokens (
    id          SERIAL PRIMARY KEY,
    token       VARCHAR(36) NOT NULL UNIQUE,
    status      token_status NOT NULL DEFAULT 'PENDING',
    expires_at  TIMESTAMPTZ NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    user_id     INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX idx_refresh_tokens_token ON refresh_tokens(token);
CREATE INDEX idx_refresh_tokens_user_status ON refresh_tokens(user_id, status);
