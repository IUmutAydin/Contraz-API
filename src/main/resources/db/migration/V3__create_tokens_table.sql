CREATE TABLE IF NOT EXISTS tokens (
    id           INTEGER  GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    token        VARCHAR(255),
    created_at   TIMESTAMP,
    expires_at   TIMESTAMP,
    validated_at TIMESTAMP,
    user_id      INTEGER NOT NULL,
    CONSTRAINT fk_tokens_user_id
        FOREIGN KEY (user_id)
        REFERENCES users(user_id)
        ON DELETE CASCADE
);
