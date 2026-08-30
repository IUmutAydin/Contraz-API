CREATE TABLE club_banner_metadata (
    id                   SERIAL PRIMARY KEY,
    club_id              INTEGER NOT NULL,
    uploaded_by_user_id  INTEGER NOT NULL,
    original_name        VARCHAR(255) NOT NULL,
    object_key           VARCHAR(512) NOT NULL UNIQUE,
    content_type         VARCHAR(128) NOT NULL,
    size_bytes           BIGINT NOT NULL,
    status               file_status NOT NULL DEFAULT 'PENDING',
    deleted              BOOLEAN NOT NULL DEFAULT FALSE,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ,
    expires_at           TIMESTAMPTZ
);

CREATE INDEX idx_club_banner_metadata_club
    ON club_banner_metadata (club_id, deleted, created_at DESC);

CREATE INDEX idx_club_banner_metadata_pending_cleanup
    ON club_banner_metadata (status, expires_at) WHERE status = 'PENDING';

CREATE TABLE club_membership_access (
    id          SERIAL PRIMARY KEY,
    club_id     INTEGER NOT NULL,
    user_id     INTEGER NOT NULL,
    role        VARCHAR(20) NOT NULL,
    status      VARCHAR(20) NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ,
    deleted     BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_club_membership_access_club_user UNIQUE (club_id, user_id)
);

CREATE INDEX idx_club_membership_access_user_status
    ON club_membership_access (user_id, status, role) WHERE deleted = FALSE;

CREATE INDEX idx_club_membership_access_club_status
    ON club_membership_access (club_id, status, role) WHERE deleted = FALSE;
