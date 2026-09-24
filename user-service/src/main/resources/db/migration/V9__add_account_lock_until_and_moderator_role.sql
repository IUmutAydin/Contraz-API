ALTER TABLE users
    ADD COLUMN account_locked_until TIMESTAMPTZ;

CREATE INDEX idx_users_account_locked_until
    ON users (account_locked, account_locked_until)
    WHERE account_locked = TRUE;

INSERT INTO role (name)
VALUES ('MODERATOR')
ON CONFLICT (name) DO NOTHING;
