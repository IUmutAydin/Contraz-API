CREATE TABLE role (
    id   SERIAL PRIMARY KEY,
    name      VARCHAR(50) NOT NULL UNIQUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ,
    deleted   BOOLEAN NOT NULL DEFAULT FALSE
);

INSERT INTO role (name) VALUES ('USER'), ('ADMIN');

CREATE TABLE users (
    id       SERIAL PRIMARY KEY,
    first_name    VARCHAR(50) NOT NULL,
    last_name    VARCHAR(50) NOT NULL,
    user_name      VARCHAR(50) NOT NULL UNIQUE,
    birth_date    DATE,
    email         VARCHAR(100) NOT NULL UNIQUE,
    password      VARCHAR(255) NOT NULL,
    account_locked BOOLEAN NOT NULL DEFAULT FALSE,
    enabled       BOOLEAN NOT NULL DEFAULT FALSE,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ,
    deleted       BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE user_role (
    user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role_id INTEGER NOT NULL REFERENCES role(id) ON DELETE CASCADE,
    PRIMARY KEY (user_id, role_id)
);

CREATE TABLE tokens (
    id          SERIAL PRIMARY KEY,
    token       VARCHAR(255) NOT NULL,
    type        token_type NOT NULL,
    status      token_status NOT NULL DEFAULT 'PENDING',
    created_at  TIMESTAMPTZ NOT NULL,
    expires_at  TIMESTAMPTZ NOT NULL,
    validated_at TIMESTAMPTZ,
    user_id     INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE
);

CREATE UNIQUE INDEX idx_tokens_unique_pending ON tokens (token, type) WHERE status = 'PENDING';

CREATE INDEX idx_tokens_user_status ON tokens (user_id, status);
CREATE INDEX idx_tokens_status_expires ON tokens (status, expires_at);
CREATE INDEX idx_tokens_status_created ON tokens (status, created_at);
