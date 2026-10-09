CREATE TABLE oauth_revocation_jobs (
    id SERIAL PRIMARY KEY,
    provider oauth_provider NOT NULL,
    token_ciphertext TEXT NOT NULL,
    token_type VARCHAR(20) NOT NULL,
    attempt_count INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    lease_until TIMESTAMPTZ,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT chk_oauth_revocation_jobs_token_type
        CHECK (token_type IN ('REFRESH_TOKEN', 'ACCESS_TOKEN')),
    CONSTRAINT chk_oauth_revocation_jobs_attempt_count
        CHECK (attempt_count >= 0)
);

CREATE INDEX idx_oauth_revocation_jobs_ready
    ON oauth_revocation_jobs (next_attempt_at, lease_until, id);
