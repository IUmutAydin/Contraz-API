CREATE TABLE IF NOT EXISTS debate_participants (
    participant_id INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    debate_id      INTEGER            NOT NULL REFERENCES debates(debate_id) ON DELETE CASCADE,
    user_id        INTEGER            NOT NULL REFERENCES users(user_id),
    side           participant_side,
    role           participant_role   NOT NULL DEFAULT 'PARTICIPANT',
    status         participant_status NOT NULL DEFAULT 'INVITED',
    created_at     TIMESTAMPTZ        NOT NULL,

    CONSTRAINT uq_debate_user UNIQUE (debate_id, user_id)
);
