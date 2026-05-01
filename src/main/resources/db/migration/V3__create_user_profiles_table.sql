CREATE TABLE IF NOT EXISTS user_profiles (
    profile_id          INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id             INTEGER      NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    bio                 TEXT,
    education           VARCHAR(255),
    profile_picture_url VARCHAR(500),
    location            VARCHAR(255),
    created_at          TIMESTAMPTZ  NOT NULL,
    updated_at          TIMESTAMPTZ,
    deleted             BOOLEAN      NOT NULL DEFAULT false,

    CONSTRAINT uq_profile_user UNIQUE (user_id)
);
