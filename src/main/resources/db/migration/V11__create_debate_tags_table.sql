CREATE TABLE IF NOT EXISTS debate_tags (
    debate_id INTEGER NOT NULL REFERENCES debates(debate_id) ON DELETE CASCADE,
    tag_id    INTEGER NOT NULL REFERENCES tags(tag_id) ON DELETE CASCADE,

    CONSTRAINT pk_debate_tags PRIMARY KEY (debate_id, tag_id)
);
