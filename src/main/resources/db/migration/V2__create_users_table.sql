CREATE TABLE IF NOT EXISTS users (
    user_id       INTEGER  GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    first_name    VARCHAR(255),
    last_name     VARCHAR(255),
    birth_date    DATE,
    email         VARCHAR(255) UNIQUE,
    password      VARCHAR(255),
    account_locked BOOLEAN NOT NULL DEFAULT false,
    enabled        BOOLEAN NOT NULL DEFAULT false,
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at     TIMESTAMP WITH TIME ZONE,
    deleted        BOOLEAN                  NOT NULL DEFAULT false
);
