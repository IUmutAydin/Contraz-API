CREATE TYPE token_type AS ENUM (
    'ACTIVATION',
    'PASSWORD_RESET',
    'EMAIL_CHANGE'
);

CREATE TYPE token_status AS ENUM (
    'PENDING',
    'USED',
    'EXPIRED',
    'REVOKED'
);

CREATE TYPE account_status AS ENUM (
    'PENDING_ACTIVATION',
    'ACTIVE',
    'DEACTIVATED'
);

CREATE TYPE club_visibility AS ENUM (
    'PUBLIC',
    'PRIVATE'
);

CREATE TYPE club_membership_role AS ENUM (
    'CREATOR',
    'MODERATOR',
    'MEMBER'
);

CREATE TYPE club_membership_status AS ENUM (
    'INVITED',
    'JOIN_REQUESTED',
    'ACCEPTED',
    'DECLINED',
    'KICKED',
    'LEFT'
);

CREATE TYPE moderation_target_type AS ENUM (
    'PROFILE',
    'PROFILE_PICTURE',
    'CLUB',
    'CLUB_BANNER',
    'DEBATE',
    'CHAT',
    'ARGUMENT'
);

CREATE TYPE moderation_report_status AS ENUM (
    'IN_REVIEW',
    'ACTIONED',
    'DISMISSED'
);

CREATE TYPE moderation_action_decision AS ENUM (
    'WARNING',
    'TEMP_BAN',
    'PERMANENT_BAN'
);

CREATE TABLE role (
    id SERIAL PRIMARY KEY,
    name VARCHAR(50) NOT NULL UNIQUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ,
    deleted BOOLEAN NOT NULL DEFAULT FALSE
);

INSERT INTO role (name)
VALUES
    ('USER'),
    ('ADMIN'),
    ('MODERATOR');

CREATE TABLE users (
    id SERIAL PRIMARY KEY,
    first_name VARCHAR(50) NOT NULL,
    last_name VARCHAR(50) NOT NULL,
    user_name VARCHAR(50) NOT NULL UNIQUE,
    birth_date DATE,
    email VARCHAR(100) NOT NULL,
    password VARCHAR(255),
    account_locked BOOLEAN NOT NULL DEFAULT FALSE,
    account_locked_until TIMESTAMPTZ,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    account_status account_status NOT NULL DEFAULT 'PENDING_ACTIVATION',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ,
    deleted BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE UNIQUE INDEX uq_users_email_lower
    ON users (LOWER(email));

CREATE INDEX idx_users_account_locked_until
    ON users (account_locked, account_locked_until)
    WHERE account_locked = TRUE;

CREATE TABLE user_role (
    user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role_id INTEGER NOT NULL REFERENCES role(id) ON DELETE CASCADE,
    PRIMARY KEY (user_id, role_id)
);
