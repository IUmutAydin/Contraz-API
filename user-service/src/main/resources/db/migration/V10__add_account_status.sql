CREATE TYPE account_status AS ENUM ('PENDING_ACTIVATION', 'ACTIVE', 'DEACTIVATED');

ALTER TABLE users
    ADD COLUMN account_status account_status;

UPDATE users
SET account_status = CASE
    WHEN deleted = TRUE THEN 'DEACTIVATED'::account_status
    WHEN enabled = TRUE THEN 'ACTIVE'::account_status
    ELSE 'PENDING_ACTIVATION'::account_status
END;

UPDATE users
SET enabled = TRUE
WHERE account_status = 'DEACTIVATED'::account_status;

UPDATE users
SET deleted = FALSE;

ALTER TABLE users
    ALTER COLUMN account_status SET NOT NULL,
    ALTER COLUMN account_status SET DEFAULT 'PENDING_ACTIVATION';
