CREATE TYPE oauth_provider AS ENUM (
    'GOOGLE',
    'APPLE'
);

CREATE TABLE oauth_identities (
    id SERIAL PRIMARY KEY,
    user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    provider oauth_provider NOT NULL,
    subject VARCHAR(255) NOT NULL,
    apple_refresh_token_ciphertext TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_oauth_identities_provider_subject UNIQUE (provider, subject)
);

CREATE INDEX idx_oauth_identities_user_id
    ON oauth_identities (user_id);
