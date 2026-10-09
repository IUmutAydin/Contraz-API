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
