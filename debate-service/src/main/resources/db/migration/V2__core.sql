CREATE TABLE tags (
    tag_id INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    usage_count INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_tags_name UNIQUE (name)
);

CREATE TABLE clubs (
    club_id SERIAL PRIMARY KEY,
    title VARCHAR(120) NOT NULL,
    description VARCHAR(2000),
    rules VARCHAR(5000),
    banner_ref VARCHAR(500),
    visibility club_visibility NOT NULL,
    creator_user_id INTEGER NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ,
    deleted BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE INDEX idx_clubs_active_created_at
    ON clubs (created_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX idx_clubs_active_creator
    ON clubs (creator_user_id)
    WHERE deleted = FALSE;

CREATE TABLE debates (
    debate_id INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    title VARCHAR(500) NOT NULL,
    description TEXT,
    creator_id INTEGER NOT NULL,
    status debate_status NOT NULL DEFAULT 'DRAFT',
    format debate_format NOT NULL DEFAULT 'ONE_VS_ONE',
    visibility debate_visibility NOT NULL DEFAULT 'PUBLIC',
    language VARCHAR(5) NOT NULL DEFAULT 'tr',
    max_participants INTEGER NOT NULL DEFAULT 2,
    scheduled_at TIMESTAMPTZ,
    started_at TIMESTAMPTZ,
    ended_at TIMESTAMPTZ,
    duration_minutes INTEGER,
    rules TEXT,
    vote_status vote_status NOT NULL DEFAULT 'CLOSED',
    vote_ends_at TIMESTAMPTZ,
    club_id INTEGER REFERENCES clubs(club_id),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT chk_debates_max_participants CHECK (max_participants >= 2),
    CONSTRAINT chk_debates_duration CHECK (duration_minutes IS NULL OR duration_minutes > 0)
);

CREATE INDEX idx_debates_club_active
    ON debates (club_id, status, created_at DESC)
    WHERE deleted = FALSE AND club_id IS NOT NULL;

CREATE TABLE debate_tags (
    debate_id INTEGER NOT NULL REFERENCES debates(debate_id) ON DELETE CASCADE,
    tag_id INTEGER NOT NULL REFERENCES tags(tag_id) ON DELETE CASCADE,
    PRIMARY KEY (debate_id, tag_id)
);

CREATE TABLE debate_participants (
    participant_id INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    debate_id INTEGER NOT NULL REFERENCES debates(debate_id) ON DELETE CASCADE,
    user_id INTEGER NOT NULL,
    side participant_side NOT NULL DEFAULT 'OBSERVER',
    role participant_role NOT NULL DEFAULT 'PARTICIPANT',
    status participant_status NOT NULL DEFAULT 'INVITED',
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_debate_user UNIQUE (debate_id, user_id)
);

CREATE INDEX idx_participants_debate_status
    ON debate_participants (debate_id, status);

CREATE TABLE votes (
    vote_id INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    debate_id INTEGER NOT NULL REFERENCES debates(debate_id) ON DELETE CASCADE,
    voter_id INTEGER NOT NULL,
    side participant_side NOT NULL,
    voted_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_vote_per_user UNIQUE (debate_id, voter_id)
);

CREATE INDEX idx_votes_debate_side
    ON votes (debate_id, side);

CREATE TABLE debate_outcomes (
    outcome_id INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    debate_id INTEGER NOT NULL REFERENCES debates(debate_id) ON DELETE CASCADE,
    winning_side participant_side,
    result_type result_type NOT NULL,
    total_votes_cast INTEGER NOT NULL DEFAULT 0,
    for_votes INTEGER NOT NULL DEFAULT 0,
    against_votes INTEGER NOT NULL DEFAULT 0,
    summary TEXT,
    decided_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    mvp_votes JSONB,
    CONSTRAINT uq_outcome_debate UNIQUE (debate_id),
    CONSTRAINT chk_outcome_votes CHECK (total_votes_cast >= 0 AND for_votes >= 0 AND against_votes >= 0)
);
