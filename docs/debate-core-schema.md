# Phase 3 — Debate Core: Database Schema Design

> PostgreSQL = transactional source of truth (relational integrity)
> MongoDB = document-shaped, frequently mutated data (sessions, arguments, chat, history)
> Redis = temporary real-time state (presence, timers, live session)

---

## 1. PostgreSQL Schema

### ENUM Types

```sql
CREATE TYPE debate_status AS ENUM (
    'DRAFT', 'SCHEDULED', 'LIVE', 'COMPLETED', 'CANCELLED'
);

CREATE TYPE debate_format AS ENUM (
    'ONE_VS_ONE', 'TEAM', 'FREE_FOR_ALL', 'PANEL'
);

CREATE TYPE debate_visibility AS ENUM (
    'PUBLIC', 'PRIVATE', 'INVITE_ONLY'
);

CREATE TYPE participant_side AS ENUM (
    'FOR', 'AGAINST', 'MODERATOR', 'OBSERVER'
);

CREATE TYPE participant_role AS ENUM (
    'CREATOR', 'PARTICIPANT', 'MODERATOR'
);

CREATE TYPE participant_status AS ENUM (
    'INVITED', 'ACCEPTED', 'DECLINED', 'KICKED', 'LEFT'
);

CREATE TYPE result_type AS ENUM (
    'WINNER', 'DRAW', 'CANCELLED', 'NO_CONTEST'
);

CREATE TYPE aggregate_type AS ENUM (
    'USER', 'PROFILE', 'DEBATE', 'PARTICIPANT', 'VOTE', 'RESULT', 'ARGUMENT', 'REACTION', 'CHAT'
);

CREATE TYPE event_type AS ENUM (
    'USER_CREATED', 'USER_UPDATED', 'USER_DELETED',
    'PROFILE_CREATED', 'PROFILE_UPDATED',
    'DEBATE_CREATED', 'DEBATE_UPDATED', 'DEBATE_STARTED', 'DEBATE_COMPLETED', 'DEBATE_CANCELLED',
    'PARTICIPANT_INVITED', 'PARTICIPANT_ACCEPTED', 'PARTICIPANT_LEFT', 'PARTICIPANT_JOINED', 'PARTICIPANT_REJOINED',
    'VOTE_CAST',
    'RESULT_DECIDED',
    'ARGUMENT_ADDED', 'ARGUMENT_UPDATED',
    'REACTION_ADDED',
    'CHAT_MESSAGE_SENT', 'CHAT_MESSAGE_EDITED', 'CHAT_MESSAGE_DELETED'
);
```

---

### Table: `user_profiles`

Extended user profile data. 1:1 with `users`. Separated from auth-related `users` table
to keep concerns apart.

| Column | Type | Constraints | Notes |
|--------|------|-------------|-------|
| profile_id | INTEGER | PK, GENERATED ALWAYS AS IDENTITY | |
| user_id | INTEGER | FK → users.user_id, UNIQUE, NOT NULL | 1:1 |
| bio | TEXT | NULLABLE | Description / about |
| education | VARCHAR(255) | NULLABLE | e.g. "Bilkent University, CS" |
| profile_picture_url | VARCHAR(500) | NULLABLE | S3 URL |
| location | VARCHAR(255) | NULLABLE | e.g. "Ankara, Turkey" |
| created_at | TIMESTAMPTZ | NOT NULL | BaseEntity |
| updated_at | TIMESTAMPTZ | NULLABLE | BaseEntity |
| deleted | BOOLEAN | NOT NULL DEFAULT false | BaseEntity |

```sql
CREATE TABLE IF NOT EXISTS user_profiles (
    profile_id         INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id            INTEGER      NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    bio                TEXT,
    education          VARCHAR(255),
    profile_picture_url VARCHAR(500),
    location           VARCHAR(255),
    created_at         TIMESTAMPTZ  NOT NULL,
    updated_at         TIMESTAMPTZ,
    deleted            BOOLEAN      NOT NULL DEFAULT false,

    CONSTRAINT uq_profile_user UNIQUE (user_id)
);
```

---

### Table: `tags`

Reusable tag library. Shared across debates.

| Column | Type | Constraints | Notes |
|--------|------|-------------|-------|
| tag_id | INTEGER | PK, GENERATED ALWAYS AS IDENTITY | |
| name | VARCHAR(100) | NOT NULL, UNIQUE | |
| slug | VARCHAR(100) | NOT NULL, UNIQUE | URL-friendly |
| usage_count | INTEGER | NOT NULL DEFAULT 0 | Denormalized counter |
| created_at | TIMESTAMPTZ | NOT NULL | |

```sql
CREATE TABLE IF NOT EXISTS tags (
    tag_id      INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    slug        VARCHAR(100) NOT NULL,
    usage_count INTEGER      NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ  NOT NULL,

    CONSTRAINT uq_tags_name UNIQUE (name),
    CONSTRAINT uq_tags_slug UNIQUE (slug)
);
```

---

### Table: `debates`

Core debate entity. `topic` is a plain VARCHAR — no separate topics table.

| Column | Type | Constraints | Notes |
|--------|------|-------------|-------|
| debate_id | INTEGER | PK, GENERATED ALWAYS AS IDENTITY | |
| title | VARCHAR(500) | NOT NULL | |
| slug | VARCHAR(500) | NOT NULL, UNIQUE | |
| description | TEXT | NULLABLE | |
| topic | VARCHAR(255) | NULLABLE | Free-form topic (e.g. "Artificial Intelligence") |
| creator_id | INTEGER | FK → users.user_id, NOT NULL | |
| status | debate_status | NOT NULL DEFAULT 'DRAFT' | |
| format | debate_format | NOT NULL DEFAULT 'ONE_VS_ONE' | |
| visibility | debate_visibility | NOT NULL DEFAULT 'PUBLIC' | |
| language | VARCHAR(5) | NOT NULL DEFAULT 'tr' | ISO 639-1 |
| max_participants | INTEGER | NOT NULL DEFAULT 2 | |
| min_upvotes_to_win | INTEGER | NULLABLE | Custom threshold |
| scheduled_at | TIMESTAMPTZ | NULLABLE | For scheduled debates |
| started_at | TIMESTAMPTZ | NULLABLE | |
| ended_at | TIMESTAMPTZ | NULLABLE | |
| duration_minutes | INTEGER | NULLABLE | Planned duration |
| cover_image_url | VARCHAR(500) | NULLABLE | Future: S3 URL |
| rules | TEXT | NULLABLE | |
| created_at | TIMESTAMPTZ | NOT NULL | BaseEntity |
| updated_at | TIMESTAMPTZ | NULLABLE | BaseEntity |
| deleted | BOOLEAN | NOT NULL DEFAULT false | BaseEntity |

```sql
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
```

---

### Table: `debate_tags`

Many-to-many join between debates and tags.

| Column | Type | Constraints | Notes |
|--------|------|-------------|-------|
| debate_id | INTEGER | FK → debates.debate_id, PK | |
| tag_id | INTEGER | FK → tags.tag_id, PK | |

```sql
CREATE TABLE IF NOT EXISTS debate_tags (
    debate_id INTEGER NOT NULL REFERENCES debates(debate_id) ON DELETE CASCADE,
    tag_id    INTEGER NOT NULL REFERENCES tags(tag_id) ON DELETE CASCADE,

    CONSTRAINT pk_debate_tags PRIMARY KEY (debate_id, tag_id)
);
```

---

### Table: `debate_participants`

Current state only — who is in the debate, on which side.
Join/leave history → MongoDB. Real-time presence → Redis.

| Column | Type | Constraints | Notes |
|--------|------|-------------|-------|
| participant_id | INTEGER | PK, GENERATED ALWAYS AS IDENTITY | |
| debate_id | INTEGER | FK → debates.debate_id, NOT NULL | |
| user_id | INTEGER | FK → users.user_id, NOT NULL | |
| side | participant_side | NULLABLE | FOR/AGAINST in structured debates |
| role | participant_role | NOT NULL DEFAULT 'PARTICIPANT' | |
| status | participant_status | NOT NULL DEFAULT 'INVITED' | |
| created_at | TIMESTAMPTZ | NOT NULL | |

```sql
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
```

---

### Table: `votes`

Audience votes on debates. Votes are **side-based**, not person-based:

- **ONE_VS_ONE**: vote FOR or AGAINST → each side has 1 participant
- **TEAM**: vote FOR or AGAINST → winning side = winning team
- **FREE_FOR_ALL / PANEL**: no votes, no outcome — `debate_outcomes` is not created

| Column | Type | Constraints | Notes |
|--------|------|-------------|-------|
| vote_id | INTEGER | PK, GENERATED ALWAYS AS IDENTITY | |
| debate_id | INTEGER | FK → debates.debate_id, NOT NULL | |
| voter_id | INTEGER | FK → users.user_id, NOT NULL | |
| side | participant_side | NOT NULL | FOR or AGAINST |
| voted_at | TIMESTAMPTZ | NOT NULL | |

```sql
CREATE TABLE IF NOT EXISTS votes (
    vote_id  INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    debate_id INTEGER           NOT NULL REFERENCES debates(debate_id) ON DELETE CASCADE,
    voter_id  INTEGER           NOT NULL REFERENCES users(user_id),
    side      participant_side  NOT NULL,
    voted_at  TIMESTAMPTZ       NOT NULL,

    CONSTRAINT uq_vote_per_user UNIQUE (debate_id, voter_id)
);
```

---

### Table: `debate_outcomes`

Final result — 1:1 with debate. Format-agnostic: tracks the **winning side** instead of
a single participant. All format types are handled:

- **ONE_VS_ONE**: winning_side = FOR or AGAINST → winner is the single participant on that side
- **TEAM**: winning_side = FOR or AGAINST → all participants on that side are winners
- **FREE_FOR_ALL**: winning_side = NULL, result_type = WINNER → use `votes` count per participant
- **DRAW / CANCELLED / NO_CONTEST**: winning_side = NULL

**Winner query (derived, not stored):**
```sql
SELECT dp.*, u.*
FROM debate_participants dp
JOIN users u ON u.user_id = dp.user_id
WHERE dp.debate_id = :debateId
  AND dp.side = :winningSide;
```

| Column | Type | Constraints | Notes |
|--------|------|-------------|-------|
| outcome_id | INTEGER | PK, GENERATED ALWAYS AS IDENTITY | |
| debate_id | INTEGER | FK → debates.debate_id, UNIQUE, NOT NULL | 1:1 |
| winning_side | participant_side | NULLABLE | FOR/AGAINST. NULL for draw/cancelled/ffa |
| result_type | result_type | NOT NULL | WINNER, DRAW, CANCELLED, NO_CONTEST |
| total_votes_cast | INTEGER | NOT NULL DEFAULT 0 | Snapshot |
| for_votes | INTEGER | NOT NULL DEFAULT 0 | |
| against_votes | INTEGER | NOT NULL DEFAULT 0 | |
| summary | TEXT | NULLABLE | AI-generated or manual |
| decided_at | TIMESTAMPTZ | NOT NULL | |
| created_at | TIMESTAMPTZ | NOT NULL | |

```sql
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
```

---

### ER Diagram (PostgreSQL)

```
users
  ├── (1:1) user_profiles
  ├── (1:N) debates.creator_id
  ├── (1:N) debate_participants.user_id
  └── (1:N) votes.voter_id

user_profiles
  └── (1:1) users

tags ── (M:N) debate_tags ── debates

debates
  ├── (1:N) debate_participants
  ├── (1:N) votes
  ├── (1:N) debate_tags
  └── (1:1) debate_outcomes

debate_participants
  └── (no FK from votes — votes target side, not participant)
```

---

## 2. MongoDB Document Structures

> MongoDB stores data that is document-shaped, frequently mutated, or append-heavy.
> Only fields that exist in PostgreSQL or are Mongo-native (arguments, chat messages)
> are included. No denormalized computed fields.
>
> **Embedding strategy:** `debate_sessions` is the core document. Other collections
> embed a `session` object (debateId, topic, format, status) so reads are self-contained.
> User info (firstName, lastName, userName) is embedded where `userId` appears — synced
> from `user_profiles` collection via outbox.

---

### Collection: `user_profiles`

Read projection of PostgreSQL `users` + `user_profiles` tables. Synced via outbox on every user change.
Other collections embed user info (firstName, lastName, userName) from this collection.

```json
{
  "_id": ObjectId("..."),
  "userId": 7,
  "firstName": "Ahmet",
  "lastName": "Yılmaz",
  "userName": "ahmet_y",
  "email": "ahmet@example.com",
  "enabled": true,
  "bio": "Software engineer passionate about AI ethics and open source.",
  "education": "Bilkent University, Computer Science",
  "profilePictureUrl": "https://s3.example.com/avatars/ahmet_y.jpg",
  "location": "Ankara, Turkey",
  "interestedTags": ["AI", "ethics", "open-source", "philosophy", "technology"],
  "createdAt": ISODate("2026-01-15T08:00:00Z"),
  "updatedAt": ISODate("2026-04-27T10:00:00Z")
}
```

---

### Collection: `debate_sessions`

Core debate metadata projection from PostgreSQL. One document per debate.
Read-heavy: debate list pages, detail pages.

```json
{
  "_id": ObjectId("..."),
  "debateId": 42,
  "topic": "Artificial Intelligence",
  "tags": ["AI", "ethics", "technology"],
  "creator": {
    "userId": 7,
    "firstName": "Ahmet",
    "lastName": "Yılmaz",
    "userName": "ahmet_y"
  },
  "status": "LIVE",
  "format": "ONE_VS_ONE",
  "visibility": "PUBLIC",
  "language": "tr",
  "maxParticipants": 2,
  "scheduledAt": null,
  "startedAt": ISODate("2026-04-27T10:00:00Z"),
  "endedAt": null,
  "durationMinutes": 60,
  "createdAt": ISODate("2026-04-27T09:00:00Z"),
  "updatedAt": ISODate("2026-04-27T10:00:00Z")
}
```

---

### Collection: `debate_participants`

Participant state and event history per debate. Separate from session because
status changes are frequent and independent from session metadata.

```json
{
  "_id": ObjectId("..."),
  "session": {
    "debateId": 42,
    "topic": "Artificial Intelligence",
    "format": "ONE_VS_ONE",
    "status": "LIVE"
  },
  "participants": [
    {
      "participantId": 15,
      "user": {
        "userId": 7,
        "firstName": "Ahmet",
        "lastName": "Yılmaz",
        "userName": "ahmet_y"
      },
      "side": "FOR",
      "role": "CREATOR",
      "status": "ACCEPTED"
    },
    {
      "participantId": 16,
      "user": {
        "userId": 8,
        "firstName": "Fatma",
        "lastName": "Sönmez",
        "userName": "fatma_s"
      },
      "side": "AGAINST",
      "role": "PARTICIPANT",
      "status": "ACCEPTED"
    }
  ],
  "events": [
    {
      "participantId": 15,
      "user": {
        "userId": 7,
        "firstName": "Ahmet",
        "lastName": "Yılmaz",
        "userName": "ahmet_y"
      },
      "event": "JOINED",
      "timestamp": ISODate("2026-04-27T09:58:00Z")
    },
    {
      "participantId": 16,
      "user": {
        "userId": 8,
        "firstName": "Fatma",
        "lastName": "Sönmez",
        "userName": "fatma_s"
      },
      "event": "JOINED",
      "timestamp": ISODate("2026-04-27T09:59:00Z")
    },
    {
      "participantId": 16,
      "user": {
        "userId": 8,
        "firstName": "Fatma",
        "lastName": "Sönmez",
        "userName": "fatma_s"
      },
      "event": "LEFT",
      "reason": "CONNECTION_LOST",
      "timestamp": ISODate("2026-04-27T10:10:00Z")
    },
    {
      "participantId": 16,
      "user": {
        "userId": 8,
        "firstName": "Fatma",
        "lastName": "Sönmez",
        "userName": "fatma_s"
      },
      "event": "REJOINED",
      "timestamp": ISODate("2026-04-27T10:12:00Z")
    }
  ],
  "createdAt": ISODate("2026-04-27T09:00:00Z"),
  "updatedAt": ISODate("2026-04-27T10:12:00Z")
}
```

---

### Collection: `debate_actions`

Arguments and reactions — the actual debate content. Write-heavy, grows independently.
Embeds session metadata so argument reads don't need a lookup.

```json
{
  "_id": ObjectId("..."),
  "session": {
    "debateId": 42,
    "topic": "Artificial Intelligence",
    "format": "ONE_VS_ONE",
    "status": "LIVE"
  },
  "arguments": [
    {
      "argumentId": "a1b2c3d4-uuid",
      "participantId": 15,
      "user": {
        "userId": 7,
        "firstName": "Ahmet",
        "lastName": "Yılmaz",
        "userName": "ahmet_y"
      },
      "side": "FOR",
      "content": "Technology has improved every aspect of human life...",
      "mediaUrl": null,
      "sequenceOrder": 1,
      "turnPosition": "OPENING",
      "createdAt": ISODate("2026-04-27T10:01:00Z"),
      "updatedAt": ISODate("2026-04-27T10:01:00Z")
    }
  ],
  "reactions": [
    {
      "argumentId": "a1b2c3d4-uuid",
      "user": {
        "userId": 3,
        "firstName": "Mehmet",
        "lastName": "Kaya",
        "userName": "mehmet_k"
      },
      "type": "FIRE",
      "createdAt": ISODate("2026-04-27T10:05:00Z")
    },
    {
      "argumentId": "a1b2c3d4-uuid",
      "user": {
        "userId": 5,
        "firstName": "Ayşe",
        "lastName": "Demir",
        "userName": "ayse_d"
      },
      "type": "CLAP",
      "createdAt": ISODate("2026-04-27T10:05:30Z")
    }
  ],
  "createdAt": ISODate("2026-04-27T10:00:00Z"),
  "updatedAt": ISODate("2026-04-27T10:05:30Z")
}
```

---

### Collection: `debate_chat`

Chat messages within debate rooms. Separate from debate content — this is audience and
participant discussion. Embeds session metadata so chat reads are self-contained.

```json
{
  "_id": ObjectId("..."),
  "session": {
    "debateId": 42,
    "topic": "Artificial Intelligence",
    "format": "ONE_VS_ONE",
    "status": "LIVE"
  },
  "messages": [
    {
      "messageId": "m1n2o3p4-uuid",
      "user": {
        "userId": 10,
        "firstName": "Zeynep",
        "lastName": "Arslan",
        "userName": "zeynep_a"
      },
      "content": "Great point about AI ethics!",
      "type": "TEXT",
      "replyTo": null,
      "createdAt": ISODate("2026-04-27T10:20:00Z"),
      "editedAt": null,
      "deleted": false
    },
    {
      "messageId": "q5r6s7t8-uuid",
      "user": {
        "userId": 7,
        "firstName": "Ahmet",
        "lastName": "Yılmaz",
        "userName": "ahmet_y"
      },
      "content": "Thanks! Here's my source:",
      "type": "TEXT",
      "replyTo": "m1n2o3p4-uuid",
      "createdAt": ISODate("2026-04-27T10:21:00Z"),
      "editedAt": null,
      "deleted": false
    }
  ],
  "createdAt": ISODate("2026-04-27T10:00:00Z"),
  "updatedAt": ISODate("2026-04-27T10:21:00Z")
}
```

---

## 3. PostgreSQL Outbox Table

### Table: `outbox_events`

Generic transactional outbox for PostgreSQL → MongoDB sync.

| Column | Type | Constraints | Notes |
|--------|------|-------------|-------|
| event_id | BIGINT | PK, GENERATED ALWAYS AS IDENTITY | |
| aggregate_type | aggregate_type | NOT NULL | e.g. 'DEBATE', 'VOTE', 'USER' |
| aggregate_id | VARCHAR(50) | NOT NULL | Entity PK as string |
| event_type | event_type | NOT NULL | e.g. 'DEBATE_CREATED' |
| payload | JSONB | NOT NULL | Full event payload |
| created_at | TIMESTAMPTZ | NOT NULL DEFAULT now() | |
| processed | BOOLEAN | NOT NULL DEFAULT false | |
| processed_at | TIMESTAMPTZ | NULLABLE | |

```sql
CREATE TABLE IF NOT EXISTS outbox_events (
    event_id       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    aggregate_type aggregate_type NOT NULL,
    aggregate_id   VARCHAR(50)    NOT NULL,
    event_type     event_type     NOT NULL,
    payload        JSONB          NOT NULL,
    created_at     TIMESTAMPTZ    NOT NULL DEFAULT now(),
    processed      BOOLEAN        NOT NULL DEFAULT false,
    processed_at   TIMESTAMPTZ
);
```

### Outbox Event Types Reference

| Aggregate Type | Event Type | Target MongoDB Collection | Notes |
|---------------|------------|--------------------------|-------|
| USER | USER_CREATED | user_profiles | Create profile document |
| USER | USER_UPDATED | user_profiles + all embeds | Sync profile + update embedded user info in participants/actions/chat |
| USER | USER_DELETED | user_profiles + all embeds | Soft-delete + clear embedded info |
| PROFILE | PROFILE_CREATED | user_profiles | Create profile fields on profile document |
| PROFILE | PROFILE_UPDATED | user_profiles + all embeds | Sync profile fields + update embedded user info |
| DEBATE | DEBATE_CREATED | debate_sessions | Create session document |
| DEBATE | DEBATE_UPDATED | debate_sessions + all session embeds | Update session + session embeds in participants/actions/chat |
| DEBATE | DEBATE_STARTED | debate_sessions + all session embeds | Update status, set startedAt |
| DEBATE | DEBATE_COMPLETED | debate_sessions + all session embeds | Update status, set endedAt |
| DEBATE | DEBATE_CANCELLED | debate_sessions + all session embeds | Mark as cancelled |
| PARTICIPANT | PARTICIPANT_INVITED | debate_participants.participants | Add to participant list with user embed |
| PARTICIPANT | PARTICIPANT_ACCEPTED | debate_participants.participants | Update status |
| PARTICIPANT | PARTICIPANT_LEFT | debate_participants.participants | Update status |
| PARTICIPANT | PARTICIPANT_JOINED | debate_participants.events | Append event with user embed |
| PARTICIPANT | PARTICIPANT_REJOINED | debate_participants.events | Append event with user embed |
| VOTE | VOTE_CAST | debate_sessions | Recalculate side vote counts |
| RESULT | RESULT_DECIDED | debate_sessions | Update outcome |
| ARGUMENT | ARGUMENT_ADDED | debate_actions.arguments | Push argument with user embed |
| ARGUMENT | ARGUMENT_UPDATED | debate_actions.arguments | Update argument |
| REACTION | REACTION_ADDED | debate_actions.reactions | Push reaction with user embed |
| CHAT | CHAT_MESSAGE_SENT | debate_chat.messages | Push message with user embed |
| CHAT | CHAT_MESSAGE_EDITED | debate_chat.messages | Update message |
| CHAT | CHAT_MESSAGE_DELETED | debate_chat.messages | Soft-delete message |

---

## 4. Entity Relations (JPA Layer)

### Package Structure

```
src/main/java/com/founder/debateapp/entity/
├── BaseEntity.java                        # createdAt, updatedAt, deleted (@MappedSuperclass)
├── role/Role.java                         # (existing)
├── user/
│   ├── User.java                          # (existing)
│   ├── UserProfile.java                   # user_profiles table
│   └── Token.java                         # (existing)
├── debate/
│   ├── Tag.java                           # tags table
│   ├── Debate.java                        # debates table
│   ├── DebateParticipant.java             # debate_participants table
│   ├── Vote.java                          # votes table
│   └── DebateOutcome.java                 # debate_outcomes table
└── outbox/
    ├── OutboxEvent.java                   # outbox_events table
    ├── AggregateType.java                 # aggregate_type enum
    └── EventType.java                     # event_type enum
```

### Entity Relationships

```
User
  └── @OneToOne UserProfile profile        → mappedBy="user"

UserProfile
  └── @OneToOne User user                  (FK: user_id)

Tag
  └── (M:N via join table) Debate.tags

Debate
  ├── @ManyToOne  User.creator              (FK: creator_id)
  ├── @ManyToMany Tag.tags                  (join table: debate_tags)
  ├── @OneToMany  DebateParticipant.debate  (FK: debate_id)
  ├── @OneToMany  Vote.debate               (FK: debate_id)
  └── @OneToOne   DebateOutcome.debate      (FK: debate_id)

DebateParticipant
  ├── @ManyToOne User.user                  (FK: user_id)
  └── @ManyToOne Debate.debate              (FK: debate_id)

Vote
  ├── @ManyToOne Debate.debate              (FK: debate_id)
  └── @ManyToOne User.voter                 (FK: voter_id)

DebateOutcome
  └── @OneToOne  Debate.debate              (FK: debate_id)

OutboxEvent (standalone — no FK relationships)
```

### Key JPA Annotations by Entity

**UserProfile.java**
```
@Table(name = "user_profiles")
  @OneToOne User user
  String bio
  String education
  String profilePictureUrl
  String location
```

**Debate.java**
```
@Table(name = "debates")
  @ManyToOne  User creator
  @ManyToMany Set<Tag> tags              → @JoinTable "debate_tags"
  @OneToMany  List<DebateParticipant> participants
  @OneToMany  List<Vote> votes
  @OneToOne   DebateOutcome outcome       → mappedBy="debate"
  @Enumerated(EnumType.STRING) debate_status status
  @Enumerated(EnumType.STRING) debate_format format
  @Enumerated(EnumType.STRING) debate_visibility visibility
```

**DebateParticipant.java** (no BaseEntity — only has created_at)
```
@Table(name = "debate_participants")
  @ManyToOne User user
  @ManyToOne Debate debate
  @Enumerated(EnumType.STRING) participant_side side
  @Enumerated(EnumType.STRING) participant_role role
  @Enumerated(EnumType.STRING) participant_status status
```

**Vote.java** (no BaseEntity — only has voted_at)
```
@Table(name = "votes")
  @ManyToOne Debate debate
  @ManyToOne User voter
  @Enumerated(EnumType.STRING) participant_side side
```

**DebateOutcome.java**
```
@Table(name = "debate_outcomes")
  @OneToOne Debate debate
  @Enumerated(EnumType.STRING) participant_side winningSide
  @Enumerated(EnumType.STRING) result_type resultType
```

**Tag.java**
```
@Table(name = "tags")
  @ManyToMany(mappedBy="tags") Set<Debate> debates
```

---

## 5. Redis Key Patterns (Phase 4 preview)

Temporary, volatile state only. Not persisted permanently.

| Key Pattern | Type | TTL | Purpose |
|-------------|------|-----|---------|
| `debate:{id}:views` | INCR | — | View counter (periodic sync to PG) |
| `debate:{id}:presence` | SET | — | User IDs currently in room |
| `debate:{id}:state` | HASH | — | Current turn, timer, status |
| `debate:{id}:typing` | SET | 5s | Users currently typing |
| `debate:{id}:live_viewers` | INCR/DECR | — | Live viewer count |
| `user:{id}:sessions` | SET | — | Active debate session IDs |
| `rate_limit:{ip}:auth` | INCR | 60s | Login rate limiting |
