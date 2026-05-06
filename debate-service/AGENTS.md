# AGENTS.md — debate-service

> Port: 8088 | Package: `com.founder.debateapp` | DB: PostgreSQL (`debate_db`) + MongoDB + Redis
> Kafka: **Consumer only** — consumes from `user.events`

---

## Security

```
Gateway → X-Gateway-Secret + X-User-Id + X-User-Email + X-User-Roles
    → HeaderAuthFilter verifies secret → UserPrincipal → SecurityContext
    → Controller: @AuthenticationPrincipal UserPrincipal currentUser
```

- **NO JwtService** — HeaderAuthFilter only
- `UserPrincipal` — record(id, email, authorities)
- `currentUser.id()` → Integer userId (used in all services)

---

## Package Structure

```
com.founder.debateapp/
├── config/
│   ├── BeanConfig.java
│   ├── MongoConfig.java
│   ├── RedisConfig.java
│   └── RedisProperties.java
├── controller/
│   ├── debate/               ← all debate endpoints
│   └── presence/             ← heartbeat + online users
├── document/
│   ├── debate/               ← MongoDB documents (DebateSessionDocument, etc.)
│   └── user/                 ← UserProfileDocument
├── dto/
│   ├── request/              ← Java records + Jakarta Validation
│   └── response/             ← Java records + @Builder
├── entity/
│   └── debate/               ← JPA entities (NO User entity!)
│       ├── Debate.java       ← Integer creatorId
│       ├── DebateParticipant.java ← Integer userId
│       ├── Vote.java         ← Integer voterId
│       ├── Tag.java
│       └── DebateOutcome.java
├── exception/
│   ├── error/                ← domain-specific exceptions
│   └── handler/
│       ├── DebateExceptionHandler.java  ← @Order(1)
│       └── GlobalExceptionHandler.java  ← @Order()
├── mapper/                   ← MapStruct mappers
├── repository/
│   ├── debate/               ← JPA repositories
│   ├── outbox/               ← OutboxEventRepository
│   └── mongo/                ← MongoTemplate repositories (NO MongoRepository)
├── security/
│   ├── HeaderAuthFilter.java
│   ├── UserPrincipal.java
│   └── SecurityConfig.java
└── service/
    ├── core/                 ← PG-First services (Debate, Participant, Vote)
    ├── document/             ← MongoDB services (Argument, Chat, Reaction, Session)
    ├── redis/                ← Redis cache + presence services
    │   ├── DebateCacheService.java
    │   ├── UserProfileCacheService.java
    │   ├── PresenceService.java
    │   └── cache/            ← CachedLiveDebate, CachedUserProfile, etc.
    ├── query/                ← Read orchestration (DebateQueryService)
    └── sync/                 ← Outbox + listeners
        ├── outbox/           ← OutboxHelper, OutboxProcessor
        ├── listener/
        │   ├── mongo/        ← MongoDebateSessionListener, MongoParticipantListener
        │   └── redis/        ← RedisDebateCacheListener, RedisBroadcastListener
        └── event/            ← 17 event records
```

---

## Data Flow Patterns

| Pattern | Flow | When |
|---------|------|------|
| **PG-First** | Write → PG + OutboxEvent → @TransactionalEventListener → MongoDB + Redis | Debate, Participant, Vote |
| **Mongo-First** | Write → MongoDB directly | Argument, Chat, Reaction |
| **Read** | GET → Redis → miss → MongoDB aggregation | All read endpoints |
| **Kafka Consume** | user.events → MongoDB UserProfileDocument + Redis CachedUserProfile | UserEventConsumer |

---

## API Endpoints

Base path: `/api/v1`

| Method | Path | Description |
|--------|------|-------------|
| POST | `/debate` | Create debate |
| PUT | `/debate/{id}` | Update debate |
| PATCH | `/debate/{id}` | Partial update |
| DELETE | `/debate/{id}` | Soft-delete |
| GET | `/debates` | List (paginated, filtered) |
| GET | `/debates/{id}` | Detail |
| GET | `/debates/live` | Live debates (Redis cached) |
| GET | `/debates/{id}/participants` | Participants (?status=) |
| GET | `/debates/{id}/participants/live` | Live participants (Redis) |
| GET | `/debates/{id}/arguments` | Arguments |
| GET | `/debates/{id}/chat` | Chat messages |
| GET | `/debates/{id}/votes` | Vote counts |
| POST | `/debates/{id}/start` | Start debate |
| POST | `/debates/{id}/end` | End debate |
| POST | `/debates/{id}/cancel` | Cancel debate |
| POST | `/debates/{id}/join` | Join |
| POST | `/debates/{id}/invite` | Invite |
| POST | `/debates/{id}/accept` | Accept |
| POST | `/debates/{id}/approve/{userId}` | Approve |
| POST | `/debates/{id}/decline` | Decline |
| POST | `/debates/{id}/leave` | Leave |
| DELETE | `/debates/{id}/kick/{userId}` | Kick |
| POST | `/debates/{id}/moderator/{userId}` | Assign moderator |
| DELETE | `/debates/{id}/moderator/{userId}` | Remove moderator |
| POST | `/debates/{id}/vote` | Cast vote |
| POST | `/debates/{id}/argument` | Add argument |
| PUT | `/debates/{id}/argument/{argId}` | Update argument |
| POST | `/debates/{id}/argument/{argId}/react` | Add reaction |
| POST | `/debates/{id}/chat` | Send message |
| PUT | `/debates/{id}/chat/{msgId}` | Edit message |
| DELETE | `/debates/{id}/chat/{msgId}` | Delete message |
| PATCH | `/debates/{id}/side/{userId}` | Change side |
| POST | `/presence/heartbeat` | Heartbeat |
| GET | `/presence/online` | Online users |

---

## Entities (JPA — debate domain only)

All extend `BaseEntity` (createdAt, updatedAt, deleted). ID: `Integer` + `IDENTITY`.

| Entity | Key Fields | Notes |
|--------|-----------|-------|
| Debate | creatorId (Integer), title, topic, description, status, format, sideType, visibility | NO FK to users |
| DebateParticipant | userId (Integer), debateId, side, role, status | NO FK to users |
| Vote | voterId (Integer), debateId, side | NO FK to users |
| Tag | name | |
| DebateOutcome | debateId, winningSide, totalFor, totalAgainst | |

---

## MongoDB Documents

| Document | Purpose |
|----------|---------|
| DebateSessionDocument | Live debate session projection (synced via outbox) |
| UserProfileDocument | User profile projection (synced via Kafka consumer) |
| UserEmbed | Embedded in arguments/chat messages |

**Rules:** MongoTemplate only, aggregation pipeline, no MongoRepository extend.

---

## Redis Cache Strategy

### Key Structure

| Key Pattern | Type | Content | TTL |
|-------------|------|---------|-----|
| `debate:live:{id}` | Hash | 16 fields (title, topic, status...) | 2h |
| `debate:live:ids` | Set | LIVE debate ID strings | 2h |
| `debate:votes:{id}` | Hash | FOR count, AGAINST count | 2h |
| `debate:participant:{id}:{userId}` | Hash | side, role, status | 2h |
| `debate:participants:{id}` | Set | ACCEPTED userId strings only | 2h |
| `user:profile:{userId}` | Hash | userId, username, firstName, lastName, avatarUrl | 2h |
| `presence:user:{userId}` | Hash | status, lastSeen, currentDebate | 60s |
| `presence:online` | Set | Online userId strings | 60s |

### Participant Cache Logic

| Event | Hash Update | Set Update |
|-------|-----------|-----------|
| ParticipantJoined (PUBLIC→ACCEPTED) | ✅ write | ✅ add userId |
| ParticipantAccepted (INVITE_ONLY→ACCEPTED) | ✅ write | ✅ add userId |
| ParticipantJoinRequested (INVITE_ONLY) | ✅ write | ❌ no Set add |
| ParticipantInvited (INVITE_ONLY) | ✅ write | ❌ no Set add |
| ParticipantLeft | ✅ status=LEFT | ✅ remove userId |
| ParticipantKicked | ✅ status=KICKED | ✅ remove userId |
| SideChanged | ✅ update side | — |
| ModeratorAssigned/Removed | ✅ update role | — |

---

## Outbox Pattern (PG-First writes)

```
CoreService.save(entity) + OutboxHelper.publishAndSave(event) — same @Transactional
    → @TransactionalEventListener(AFTER_COMMIT) + @Async
        → Listener updates MongoDB/Redis
    → OutboxProcessor (@Scheduled 30s) — fallback for missed events
```

---

## Kafka Consumer (user.events)

**CRITICAL — NOT YET IMPLEMENTED**

Consumer should:
1. `UserCreatedEvent` → upsert `UserProfileDocument` in MongoDB + cache `CachedUserProfile` in Redis
2. `UserUpdatedEvent` → update username/email/firstName/lastName in MongoDB + Redis
3. `ProfileUpdatedEvent` → update bio/education/avatar/location in MongoDB + Redis
4. `UserDeletedEvent` → mark deleted in MongoDB + invalidate Redis cache

Dependencies ready: `MongoUserProfileRepository`, `UserProfileCacheService`, `CachedUserProfile`, `UserProfileDocument`

---

## Flyway Migrations

| Version | File | Content |
|---------|------|---------|
| V1 | `create_enums.sql` | 9 enums |
| V2 | `create_tables.sql` | All tables (NO FK to users) |
| V3 | `create_outbox_events.sql` | `outbox_events` |
| V4 | `seed_data.sql` | 15 tags, 12 debates, 35 participants, 35 votes, 4 outcomes |

---

## Test Plan

### Unit Tests (`src/test/.../unit/`)

| Class | What to test |
|-------|-------------|
| DebateServiceTest | CRUD, access control (creator only), status transitions |
| ParticipantServiceTest | join/invite/accept/approve/decline/leave/kick, side validation |
| VoteServiceTest | cast vote, double vote prevention, count |
| ArgumentServiceTest | add/update, Mongo-First, UserEmbed creation |
| ChatServiceTest | send/edit/delete, Mongo-First |
| ReactionServiceTest | add reaction |
| DebateCacheServiceTest | cache read/write/invalidate |
| UserProfileCacheServiceTest | cache read/write |
| PresenceServiceTest | heartbeat, online tracking |
| OutboxHelperTest / OutboxProcessorTest | event publishing, fallback processing |

### Integration Tests (`src/test/.../integration/`)

Containers: PostgreSQL + MongoDB + Redis (all Testcontainers)

| Class | What to test |
|-------|-------------|
| DebateControllerIT | CRUD, lifecycle, access control |
| DebateParticipantControllerIT | join/invite/accept/leave/kick |
| DebateVoteControllerIT | cast vote, counts |
| DebateChatControllerIT | send/edit/delete messages |
| PresenceControllerIT | heartbeat, online users |

---

## TODO

- [ ] **Kafka consumer for user events** (CRITICAL)
- [ ] Rate limit filter/interceptor
- [ ] WebSocket (STOMP)
- [ ] Unit tests (all services)
- [ ] Integration tests (all controllers)
- [ ] Kafka consumer IT tests
