CREATE TABLE legal_acceptances (
    id SERIAL PRIMARY KEY,
    user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    document_key VARCHAR(40) NOT NULL,
    document_version VARCHAR(100) NOT NULL,
    locale VARCHAR(20) NOT NULL,
    accepted_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT chk_legal_acceptances_document_key
        CHECK (document_key IN ('TERMS_OF_SERVICE', 'COMMUNITY_GUIDELINES')),
    CONSTRAINT uq_legal_acceptances_user_document
        UNIQUE (user_id, document_key, document_version, locale)
);

CREATE INDEX idx_legal_acceptances_user_accepted_at
    ON legal_acceptances (user_id, accepted_at DESC);
