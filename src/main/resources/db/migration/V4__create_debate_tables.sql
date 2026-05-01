CREATE TABLE IF NOT EXISTS tags (
    tag_id      INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    slug        VARCHAR(100) NOT NULL,
    usage_count INTEGER      NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ  NOT NULL,

    CONSTRAINT uq_tags_name UNIQUE (name),
    CONSTRAINT uq_tags_slug UNIQUE (slug)
);

CREATE TABLE IF NOT EXISTS debates (
    debate_id          INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    title              VARCHAR(500)       NOT NULL,
    slug               VARCHAR(500)       NOT NULL,
    description        TEXT,
    topic              VARCHAR(255),
    creator_id         INTEGER            NOT NULL REFERENCES users(user_id),
    status             debate_status      NOT NULL DEFAULT 'DRAFT',
    format             debate_format      NOT NULL DEFAULT 'ONE_VS_ONE',
    visibility         debate_visibility  NOT NULL DEFAULT 'PUBLIC',
    language           VARCHAR(5)         NOT NULL DEFAULT 'tr',
    max_participants   INTEGER            NOT NULL DEFAULT 2,
    min_upvotes_to_win INTEGER,
    scheduled_at       TIMESTAMPTZ,
    started_at         TIMESTAMPTZ,
    ended_at           TIMESTAMPTZ,
    duration_minutes   INTEGER,
    cover_image_url    VARCHAR(500),
    rules              TEXT,
    created_at         TIMESTAMPTZ        NOT NULL,
    updated_at         TIMESTAMPTZ,
    deleted            BOOLEAN            NOT NULL DEFAULT false,

    CONSTRAINT uq_debates_slug UNIQUE (slug)
);

CREATE TABLE IF NOT EXISTS debate_tags (
    debate_id INTEGER NOT NULL REFERENCES debates(debate_id) ON DELETE CASCADE,
    tag_id    INTEGER NOT NULL REFERENCES tags(tag_id) ON DELETE CASCADE,

    CONSTRAINT pk_debate_tags PRIMARY KEY (debate_id, tag_id)
);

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

CREATE TABLE IF NOT EXISTS votes (
    vote_id  INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    debate_id INTEGER           NOT NULL REFERENCES debates(debate_id) ON DELETE CASCADE,
    voter_id  INTEGER           NOT NULL REFERENCES users(user_id),
    side      participant_side  NOT NULL,
    voted_at  TIMESTAMPTZ       NOT NULL,

    CONSTRAINT uq_vote_per_user UNIQUE (debate_id, voter_id)
);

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
