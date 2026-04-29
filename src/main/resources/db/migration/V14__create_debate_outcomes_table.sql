CREATE TABLE IF NOT EXISTS debate_outcomes (
    outcome_id       INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    debate_id        INTEGER           NOT NULL REFERENCES debates(debate_id) ON DELETE CASCADE,
    winning_side     participant_side,
    result_type      result_type       NOT NULL,
    total_votes_cast INTEGER           NOT NULL DEFAULT 0,
    for_votes        INTEGER           NOT NULL DEFAULT 0,
    against_votes    INTEGER           NOT NULL DEFAULT 0,
    summary          TEXT,
    decided_at       TIMESTAMPTZ       NOT NULL,
    created_at       TIMESTAMPTZ       NOT NULL,

    CONSTRAINT uq_outcome_debate UNIQUE (debate_id)
);
