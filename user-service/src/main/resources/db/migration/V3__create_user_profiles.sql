CREATE TABLE user_profiles (
    id                 SERIAL PRIMARY KEY,
    user_id            INTEGER NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    bio                TEXT,
    education          VARCHAR(255),
    profile_picture_url VARCHAR(500),
    location           VARCHAR(255),
    created_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at         TIMESTAMPTZ,
    deleted            BOOLEAN NOT NULL DEFAULT FALSE
);
