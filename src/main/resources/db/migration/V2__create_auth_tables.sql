CREATE TABLE IF NOT EXISTS role (
    role_id    INTEGER  GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name       VARCHAR(255) UNIQUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE,
    deleted    BOOLEAN                  NOT NULL DEFAULT false
);

CREATE TABLE IF NOT EXISTS users (
    user_id       INTEGER  GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    first_name    VARCHAR(255),
    last_name     VARCHAR(255),
    username      VARCHAR(255) UNIQUE,
    birth_date    DATE,
    email         VARCHAR(255) UNIQUE,
    password      VARCHAR(255),
    account_locked BOOLEAN NOT NULL DEFAULT false,
    enabled        BOOLEAN NOT NULL DEFAULT false,
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at     TIMESTAMP WITH TIME ZONE,
    deleted        BOOLEAN                  NOT NULL DEFAULT false
);

CREATE TABLE IF NOT EXISTS tokens (
    id           INTEGER  GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    token        VARCHAR(255),
    type         VARCHAR(255) NOT NULL,
    status       VARCHAR(255) NOT NULL DEFAULT 'PENDING',
    created_at   TIMESTAMP,
    expires_at   TIMESTAMP,
    validated_at TIMESTAMP,
    user_id      INTEGER NOT NULL,
    CONSTRAINT fk_tokens_user_id
        FOREIGN KEY (user_id)
        REFERENCES users(user_id)
        ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS user_role (
    user_id INTEGER NOT NULL,
    role_id INTEGER NOT NULL,
    CONSTRAINT fk_user_role_user_id
        FOREIGN KEY (user_id)
        REFERENCES users(user_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_user_role_role_id
        FOREIGN KEY (role_id)
        REFERENCES role(role_id)
        ON DELETE CASCADE,
    CONSTRAINT pk_user_role
        PRIMARY KEY (user_id, role_id)
);
