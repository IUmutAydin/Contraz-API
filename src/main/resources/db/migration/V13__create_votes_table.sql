CREATE TABLE IF NOT EXISTS votes (
    vote_id  INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    debate_id INTEGER           NOT NULL REFERENCES debates(debate_id) ON DELETE CASCADE,
    voter_id  INTEGER           NOT NULL REFERENCES users(user_id),
    side      participant_side  NOT NULL,
    voted_at  TIMESTAMPTZ       NOT NULL,

    CONSTRAINT uq_vote_per_user UNIQUE (debate_id, voter_id)
);
