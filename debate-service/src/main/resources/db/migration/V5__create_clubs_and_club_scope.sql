ALTER TYPE debate_visibility ADD VALUE 'CLUB';

CREATE TYPE club_visibility AS ENUM ('PUBLIC', 'PRIVATE');

CREATE TYPE club_membership_role AS ENUM ('CREATOR', 'MODERATOR', 'MEMBER');

CREATE TYPE club_membership_status AS ENUM (
    'INVITED', 'JOIN_REQUESTED', 'ACCEPTED', 'DECLINED', 'KICKED', 'LEFT'
);

CREATE TABLE clubs (
    club_id SERIAL PRIMARY KEY,
    title VARCHAR(120) NOT NULL,
    description VARCHAR(2000),
    rules VARCHAR(5000),
    banner_ref VARCHAR(500),
    visibility club_visibility NOT NULL,
    creator_user_id INTEGER NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ,
    deleted BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE INDEX idx_clubs_active_created_at
    ON clubs (created_at DESC) WHERE deleted = FALSE;

CREATE INDEX idx_clubs_active_creator
    ON clubs (creator_user_id) WHERE deleted = FALSE;

CREATE TABLE club_memberships (
    membership_id SERIAL PRIMARY KEY,
    club_id INTEGER NOT NULL,
    user_id INTEGER NOT NULL,
    role club_membership_role NOT NULL,
    status club_membership_status NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_club_memberships_club_user UNIQUE (club_id, user_id)
);

CREATE INDEX idx_club_memberships_club_status
    ON club_memberships (club_id, status);

CREATE INDEX idx_club_memberships_club_status_role
    ON club_memberships (club_id, status, role);

CREATE INDEX idx_club_memberships_user_status
    ON club_memberships (user_id, status);

ALTER TABLE debates
    ADD COLUMN club_id INTEGER REFERENCES clubs(club_id);

CREATE INDEX idx_debates_club_active
    ON debates (club_id, status, created_at DESC) WHERE deleted = FALSE AND club_id IS NOT NULL;
