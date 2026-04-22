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
