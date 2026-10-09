CREATE TABLE user_profiles (
    id SERIAL PRIMARY KEY,
    user_id INTEGER NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    bio TEXT,
    education VARCHAR(255),
    profile_picture_id VARCHAR(500),
    location VARCHAR(255),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ,
    deleted BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE tokens (
    id SERIAL PRIMARY KEY,
    token VARCHAR(255) NOT NULL,
    type token_type NOT NULL,
    status token_status NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    validated_at TIMESTAMPTZ,
    user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE
);

CREATE UNIQUE INDEX idx_tokens_unique_pending
    ON tokens (token, type)
    WHERE status = 'PENDING';

CREATE INDEX idx_tokens_user_status
    ON tokens (user_id, status);

CREATE INDEX idx_tokens_status_expires
    ON tokens (status, expires_at);

CREATE INDEX idx_tokens_status_created
    ON tokens (status, created_at);

CREATE TABLE refresh_tokens (
    id SERIAL PRIMARY KEY,
    token VARCHAR(36) NOT NULL UNIQUE,
    status token_status NOT NULL DEFAULT 'PENDING',
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX idx_refresh_tokens_token
    ON refresh_tokens (token);

CREATE INDEX idx_refresh_tokens_user_status
    ON refresh_tokens (user_id, status);
