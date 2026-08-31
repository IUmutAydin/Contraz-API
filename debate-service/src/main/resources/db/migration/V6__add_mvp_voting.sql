ALTER TYPE event_type ADD VALUE IF NOT EXISTS 'MVP_VOTE_CAST';

CREATE TABLE mvp_votes (
    vote_id      INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    debate_id    INTEGER NOT NULL REFERENCES debates(debate_id) ON DELETE CASCADE,
    voter_id     INTEGER NOT NULL,
    candidate_id INTEGER NOT NULL,
    voted_at     TIMESTAMPTZ NOT NULL,

    CONSTRAINT uq_mvp_vote_per_user UNIQUE (debate_id, voter_id),
    CONSTRAINT fk_mvp_votes_candidate_participant
        FOREIGN KEY (debate_id, candidate_id)
        REFERENCES debate_participants (debate_id, user_id)
        ON DELETE CASCADE
);

CREATE INDEX idx_mvp_votes_debate_candidate
    ON mvp_votes (debate_id, candidate_id);

ALTER TABLE debate_outcomes
    ADD COLUMN mvp_votes JSONB;
