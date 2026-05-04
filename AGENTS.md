# AGENTS.md — Debate App Project Rules

> This file defines the rules AI agents must follow when working with the project.
> Always base decisions on **actual code**, not on this document.

## Project Overview

Spring Boot 4.0.5 (Java 21) REST API. Debate-first social platform.

**Language: Turkish** — agents should respond in Turkish.

### Architecture

| Layer | Technology | Purpose |
|-------|-----------|---------|
| **Transactional / Source of Truth** | PostgreSQL 17 | Normalized relational data |
| **Read Store** | MongoDB 8 | Read-optimized document projections |
| **Sync Mechanism** | Transactional Outbox + Scheduled Poller | PG → MongoDB projections |
| **Hot Cache / Temporary State** | Redis 7 | Live debate cache, vote counts, participant tracking, presence, rate limiting |

### Data Flow

**Yol 1: PG-First** — Write → PG → Outbox → Listener → MongoDB + Redis
**Yol 2: Mongo-First** — Write → MongoDB directly (Chat, Argument, Reaction)
**Yol 3: Read** — All GET from MongoDB. Hot cache: Redis → miss → MongoDB/PG
**Yol 4: Redis-First** — Temporary state only (presence, rate limit). No PG/Mongo sync.
**Yol 5: Live Read** — LIVE debates: Redis cached participants + profiles (fallback to MongoDB for profiles)

---

## Tech Stack

| Technology | Version | Usage |
|-----------|----------|----------|
| Spring Boot | 4.0.5 | Framework |
| Java | 21 | Language |
| PostgreSQL | 17 | Primary DB (write source of truth) |
| MongoDB | 8 | Secondary DB (read store) |
| Redis | 7 | Hot cache + temporary state |
| Flyway | managed | DB Migration (PG only) |
| Spring Security | 6+ | JWT auth |
| MapStruct | 1.6.3 | DTO ↔ Entity mapping |
| Lombok | managed | Boilerplate |
| Testcontainers | managed | IT tests (PG + MongoDB + Redis) |

---

## Development Commands

```bash
./mvnw.cmd clean package -DskipTests          # Build
./mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=dev  # Dev (port 8088)
./mvnw.cmd test -pl . -Dtest="!*IT"            # Unit tests only
./mvnw.cmd test -pl . -Dtest="*IT"              # Integration tests only
docker compose up -d                             # PG + MongoDB + Redis + MailDev
./mvnw.cmd flyway:clean flyway:migrate         # Reset PG (dev only)
```

---

## Project Structure

```
src/main/java/com/founder/debateapp/
├── config/
│   ├── BeanConfig.java
│   ├── MongoConfig.java
│   ├── RedisConfig.java                    # RedisTemplate (JSON serializer)
│   └── RedisProperties.java              # TTL config: cache 2h, presence 60s
├── controller/
│   ├── auth/AuthenticationController.java
│   ├── user/UserController.java
│   ├── debate/
│   │   ├── DebateController.java          # CRUD + GET /live
│   │   ├── DebateSessionController.java   # start/end/cancel
│   │   ├── DebateParticipantController.java # join/invite/accept/leave/kick/moderator + GET participants
│   │   ├── DebateVoteController.java       # cast vote + GET votes
│   │   ├── DebateActionController.java     # argument + reaction + GET arguments
│   │   └── DebateChatController.java      # send/edit/delete + GET chat
│   └── presence/PresenceController.java   # heartbeat + online users
├── document/
│   ├── user/UserProfileDocument.java
│   └── debate/
│       ├── DebateSessionDocument.java       # compound indexes
│       ├── DebateParticipantDocument.java
│       ├── DebateActionDocument.java
│       ├── DebateChatDocument.java
│       └── embed/                         # UserEmbed, SessionEmbed, ParticipantItem, etc.
├── dto/
│   ├── request/                           # Java records + Jakarta Validation
│   └── response/                           # Java records + @Builder
├── entity/
│   ├── BaseEntity.java
│   ├── role/Role.java
│   ├── user/                              # User, UserProfile, Token
│   ├── debate/                            # Debate, DebateParticipant, Vote, DebateOutcome, Tag
│   │       └── outbox/                            # OutboxEvent, AggregateType, EventType
│   │           # EventType has eventClass field (no more EVENT_CLASS_MAP)
│   │           # AggregateType: USER, PROFILE, DEBATE, PARTICIPANT, VOTE only
├── mapper/
│   ├── UserMapper.java
│   ├── DebateMapper.java
│   ├── EventMapper.java                   # Entity → Event DTO (VoteCastEvent with previousSide)
│   ├── CacheMapper.java                  # Document → Cache DTO (CachedLiveDebate, etc.)
│   └── DocumentMapper.java               # Document → Response DTO
├── repository/
│   ├── role/, user/, debate/, outbox/      # JPA repositories
│   └── mongo/                             # MongoTemplate repositories (NOT MongoRepository)
├── security/                               # SecurityConfig, JwtFilter, JwtService
├── service/
│   ├── core/                               # PG-First services
│   │   ├── auth/, email/, user/
│   │   ├── debate/DebateService.java
│   │   ├── participant/ParticipantService.java
│   │   └── vote/VoteService.java
│   ├── document/                           # MongoDB services
│   │   ├── user/UserProfileDocumentService.java
│   │   └── debate/
│   │       ├── SessionService.java         # + read access check
│   │       ├── ParticipantDocumentService.java
│   │       ├── ArgumentService.java
│   │       ├── ReactionService.java
│   │       ├── ChatService.java
│   │       └── VoteDocumentService.java
│   ├── redis/                              # Redis services
│   │   ├── DebateCacheService.java        # Live debate + participant + vote cache + getCachedParticipants + getCachedParticipant + getCachedLiveDebate
│   │   ├── UserProfileCacheService.java    # Profile cache (read/write + getCachedProfile)
│   │   ├── PresenceService.java            # Online/offline + heartbeat
│   │   ├── RateLimitService.java          # Sliding window (not wired yet)
│   │   └── RedisPublisher.java           # Pub/Sub publisher (kept for future multi-server)
│   ├── redis/cache/                        # Cache DTO records
│   │   ├── CachedLiveDebate.java           # 16 fields, @Builder, toMap/fromMap
│   │   ├── CachedParticipant.java           # side/role/status, @Builder
│   │   └── CachedUserProfile.java          # userId/username/firstName/lastName, @Builder/@With
│   ├── query/DebateQueryService.java       # Read orchestration (Redis → Mongo fallback)
│   └── sync/
│       ├── event/                           # 14+ event records
│       ├── listener/
│       │   ├── SyncErrorHandler.java             # Centralized error handling for all listeners
│       │   ├── UserSyncListener.java        # USER + PROFILE → MongoDB
│       │   ├── DebateSyncListener.java      # DEBATE + PARTICIPANT + VOTE → MongoDB
│       │   └── outbox/OutboxHelper.java + OutboxProcessor.java
│       └── listener/redis/
│           ├── RedisDebateCacheListener.java  # 11 handlers via SyncErrorHandler
│           └── RedisProfileCacheListener.java # Profile invalidation via SyncErrorHandler
├── exception/                              # 3 @RestControllerAdvice + domain error groups
└── seeder/
    ├── MongoSeeder.java                   # @Order(1): PG → MongoDB sync
    └── RedisSeeder.java                  # @Order(2): LIVE data → Redis warm-up
```

---

## Redis Cache Strategy

### Key Structure

| Key Pattern | Type | Content | Written By | Read By | TTL |
|-------------|------|---------|------------|---------|-----|
| `debate:live:{id}` | Hash | 16 fields (title, topic, status...) | DebateStarted/Updated event | `GET /debates/live`, `getLiveParticipants` | 2h |
| `debate:live:ids` | Set | LIVE debate ID strings | warmUp/cacheLiveDebate | `getAllCachedLiveDebates()` | 2h |
| `debate:votes:{id}` | Hash | FOR count, AGAINST count | VoteCast event (INCR/DECR) | `GET /debates/{id}/votes` | 2h |
| `debate:participant:{id}:{userId}` | Hash | side, role, status | Join/Accept/Invite/SideChange/RoleChange event | `GET /debates/{id}/participants/live` | 2h |
| `debate:participants:{id}` | Set | **ACCEPTED userId strings only** | Joined/Accepted → add, Left/Kicked → remove | `participantCount`, `GET /debates/{id}/participants/live` | 2h |
| `user:profile:{userId}` | Hash | userId, username, firstName, lastName, avatarUrl | Heartbeat + cacheProfileIfMissing | `GET /debates/{id}/participants/live` (profile enrichment) | 2h |
| `presence:user:{userId}` | Hash | status, lastSeen, currentDebate | Heartbeat | `isOnline()` | 60s |
| `presence:online` | Set | Online userId strings | Heartbeat | `getOnlineUserIds()` | 60s |

### Participant Cache Logic (IMPORTANT)

The **Set** (`debate:participants:{id}`) only contains **ACCEPTED** users. This is enforced at the Redis listener level:

| Event | Hash Update | Set Update |
|-------|-----------|-----------|
| **ParticipantJoined** (PUBLIC → ACCEPTED) | ✅ write side/role/status | ✅ add userId |
| **ParticipantAccepted** (INVITE_ONLY → ACCEPTED) | ✅ write side/role/status | ✅ add userId |
| **ParticipantJoinRequested** (INVITE_ONLY) | ✅ write side/role/status | ❌ no Set add |
| **ParticipantInvited** (INVITE_ONLY) | ✅ write side/role/status | ❌ no Set add |
| **ParticipantLeft** | ✅ update status=LEFT | ✅ remove userId |
| **ParticipantKicked** | ✅ update status=KICKED | ✅ remove userId |
| **SideChanged** | ✅ update side field | — |
| **ModeratorAssigned/Removed** | ✅ update role field | — |
| **Declined** | No Redis event | — |

`DebateCacheService.cacheParticipant()` — Hash'e yazma (tüm statuslar)
`DebateCacheService.addParticipantToSet()` — Set'e ekleme (sadece ACCEPTED)
`DebateCacheService.removeParticipantFromSet()` — Set'ten kaldırma (Left/Kicked)
`DebateCacheService.updateParticipantStatus()` — Hash status güncelleme (Left/Kicked, Hash silmek yerine)

### Event Ordering Warning

`@TransactionalEventListener(phase = AFTER_COMMIT) @Async` ile farklı event'ler **paralel** işlenir. `@Order` sadece aynı event type için sıralama yapar, **farklı event'ler arası sıralama garanti değildir**. Örneğin aynı transaction'da `PARTICIPANT_JOINED` + `PARTICIPANT_SIDE_CHANGED` publish edilirse, SIDE_CHANGE önce işlenip JOIN sonra eski değeri overwrite edebilir. Mevcut kodda risk düşük (join sadece OBSERVER set ediyor) ama uzun vadede Redis hash'e `updatedAt` timestamp + compare-and-set veya Lua script ile son-write-wins garantisi eklenmeli.

### Cache Warm-up (RedisSeeder)

`RedisSeeder` runs at `@Order(2)` after `MongoSeeder`:
1. `seedLiveDebateCache()` — Finds LIVE debates from MongoDB → caches via DebateCacheService
2. `seedParticipantCache()` — Seeds ACCEPTED participants (Hash + Set)
3. `seedVoteCache()` — Seeds 2 FOR + 1 AGAINST votes per LIVE debate
4. `seedProfileCache()` — Caches LIVE debate creator profiles

### Query Flow (DebateQueryService)

- **`list()`** — MongoDB search → participantCount from Redis (LIVE) or MongoDB
- **`detail()`** — MongoDB find → participantCount from Redis (LIVE) or MongoDB
- **`liveDebates()`** — Redis only (CachedLiveDebate → DebateListResponse)
- **`votes()`** — Redis (LIVE) → MongoDB fallback

---

## Architecture Rules

### Controller Rules
- Controller **never** accesses repository directly
- Controller **never** exposes entities (always use DTOs)
- Read endpoints delegate to `DebateQueryService` (Redis → Mongo fallback) or `DocumentService`

### Service Rules
- PG-First Service: writes to PG + outbox event via `OutboxHelper`
- Mongo-First Service: writes directly to MongoDB with auth checks
- Redis Service: only cache + temporary state, **never** source of truth
- `DebateQueryService`: orchestrates Redis → MongoDB reads. Controller talks to it when multiple sources needed.

### Outbox Pattern
- `OutboxHelper.publishAndSave()` in every PG-First service, same transaction
- `@TransactionalEventListener(phase = AFTER_COMMIT)` for async MongoDB sync
- `OutboxProcessor` scheduled fallback every 30s

### DTO & Mapping Rules
- Request: Java `record`, Jakarta Validation
- Response: Java `record`, `@Builder` (constructor forbidden for response DTOs)
- Mapping: **MapStruct** — never manual response mapping (`toResponse()` YASAK)
- Cache DTO: Java `record`, `@Builder`, `toMap()`/`fromMap(Map<String,String>)` for Redis hash conversion

### Entity Rules
- `BaseEntity` → `createdAt`, `updatedAt`, `deleted`
- ID: `Integer` + `GenerationType.IDENTITY`
- Soft delete: `deleted = true`

### MongoDB Rules
- **MongoTemplate** only — `MongoRepository` extend edilmez
- All filtering/paging via **aggregation pipeline** — Java stream filtering YASAK
- DocumentService sadece MongoRepository'ye delege eder

### Redis Rules
- **RedisTemplate** with `RedisSerializer.json()` for values, `StringRedisSerializer` for keys
- No `@Cacheable` — manual cache management via service classes
- Redis is **never** source of truth — only hot cache + temporary state
- Key TTL: cache 2h, presence 60s
- `DebateCacheService.cacheParticipant()` — Hash only (no Set mutation)
- `DebateCacheService.addParticipantToSet()` — Set add (ACCEPTED only, called separately by listener)
- `DebateCacheService.removeParticipantFromSet()` — Set remove (ACCEPTED only, Left/Kicked)
- `DebateCacheService.updateParticipantStatus()` — Hash status update (Left/Kicked, Hash silmek yerine)

### Exception Handling
- `GlobalExceptionHandler` — `@Order()` (catch-all)
- `UserExceptionHandler` — `@Order(1)`
- `DebateExceptionHandler` — `@Order(1)`
- Domain handlers run **before** catch-all

### Auth & Authorization
- `@AuthenticationPrincipal User currentUser`
- Public: `/auth/**`, Swagger — everything else requires JWT
- Mongo-First auth: LIVE check + participant check + OBSERVER block
- Read access: `PUBLIC` anyone, `INVITE_ONLY` participant only

---

## API Endpoints

Base path: `/api/v1`

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| POST | `/auth/register` | Public | Register |
| POST | `/auth/authenticate` | Public | Login |
| GET | `/auth/activate-account` | Public | Activate |
| POST | `/auth/resend-activation` | Public | Resend activation |
| GET/PUT/PATCH/DELETE | `/user/me` | JWT | Profile CRUD |
| POST | `/user/me/change-email` | JWT | Email change |
| POST | `/user/me/confirm-email` | JWT | Confirm email |
| POST | `/user/me/change-password` | JWT | Password change |
| POST | `/user/me/confirm-password` | JWT | Confirm password |
| GET/PUT/PATCH | `/user/me/profile` | JWT | Extended profile |
| POST | `/debate` | JWT | Create debate |
| PUT | `/debate/{id}` | JWT | Update debate |
| PATCH | `/debate/{id}` | JWT | Partial update |
| DELETE | `/debate/{id}` | JWT | Soft-delete |
| GET | `/debates` | JWT | List (paginated, filtered) |
| GET | `/debates/{id}` | JWT | Detail |
| GET | `/debates/live` | JWT | Live debates (Redis cached) |
| GET | `/debates/{id}/participants` | JWT | Participants (?status= filter) |
| GET | `/debates/{id}/participants/live` | JWT | Live participants (Redis cache, LIVE debates only) |
| GET | `/debates/{id}/arguments` | JWT | Arguments |
| GET | `/debates/{id}/chat` | JWT | Chat messages |
| GET | `/debates/{id}/votes` | JWT | Vote counts |
| POST | `/debates/{id}/start` | JWT | Start debate |
| POST | `/debates/{id}/end` | JWT | End debate |
| POST | `/debates/{id}/cancel` | JWT | Cancel debate |
| POST | `/debates/{id}/join` | JWT | Join (no body, OBSERVER side + PARTICIPANT role) |
| POST | `/debates/{id}/invite` | JWT | Invite (side specified by inviter) |
| POST | `/debates/{id}/accept` | JWT | Accept |
| POST | `/debates/{id}/approve/{userId}` | JWT | Approve (body: `{side: FOR/AGAINST/OBSERVER}`) |
| POST | `/debates/{id}/decline` | JWT | Decline |
| POST | `/debates/{id}/leave` | JWT | Leave |
| DELETE | `/debates/{id}/kick/{userId}` | JWT | Kick |
| POST | `/debates/{id}/moderator/{userId}` | JWT | Assign moderator |
| DELETE | `/debates/{id}/moderator/{userId}` | JWT | Remove moderator |
| POST | `/debates/{id}/vote` | JWT | Cast vote |
| POST | `/debates/{id}/argument` | JWT | Add argument |
| PUT | `/debates/{id}/argument/{argId}` | JWT | Update argument |
| POST | `/debates/{id}/argument/{argId}/react` | JWT | Add reaction |
| POST | `/debates/{id}/chat` | JWT | Send message |
| PUT | `/debates/{id}/chat/{msgId}` | JWT | Edit message |
| DELETE | `/debates/{id}/chat/{msgId}` | JWT | Delete message |
| PATCH | `/debates/{id}/side/{userId}` | JWT | Change side |
| POST | `/presence/heartbeat` | JWT | Heartbeat |
| GET | `/presence/online` | JWT | Online users |

---

## Configuration

| File | Port | DB | Profile |
|------|------|----|----|
| application.yml | 8088 | — | dev (active) |
| application-dev.yml | — | PG + MongoDB + Redis | flyway enabled |
| application-prod.yml | — | env vars | flyway enabled |
| application-test.yml | — | testcontainers | Redis config |

---

## Test Strategy

### Unit Tests (`*Test.java`)

Mockito + JUnit 5. No DB. Fast. AAA pattern with `// given/when/then`.

```
src/test/java/.../unit/
├── service/
│   ├── DebateCacheServiceTest.java        # 20 tests: cache, invalidate, participants, votes, warmUp, getCachedParticipants, getCachedParticipant, getCachedLiveDebate, getCachedParticipantIds
│   ├── UserProfileCacheServiceTest.java   # 6 tests: cache, invalidate, isCached, getCachedProfile
│   ├── PresenceServiceTest.java          # 5 tests: heartbeat, offline, isOnline
│   └── ... (other service tests)
└── mapper/
    └── DocumentMapperTest.java           # 8 tests
```

### Integration Tests (`*IT.java`)

Testcontainers (PG 17 + MongoDB 8 + Redis 7). `BaseIT` manages containers, cleanup, auth.

```
src/test/java/.../integration/controller/
├── AuthenticationControllerIT.java    # 9 tests
├── UserControllerIT.java              # 11 tests
├── DebateControllerIT.java            # 11 tests
├── DebateSessionControllerIT.java     # 13 tests
├── DebateParticipantControllerIT.java # 17 tests
├── DebateVoteControllerIT.java       # 7 tests
├── DebateActionControllerIT.java      # 7 tests
└── DebateChatControllerIT.java       # 8 tests
```

---

## Known Bugs & Technical Debt

### Veri Bütünlüğü & Güvenlik (CRITICAL / HIGH)

| # | Issue | Priority |
|---|-------|----------|
| 1 | DebateService.create() tek transaction'da 2 outbox event fırlatıyor (DEBATE_CREATED + PARTICIPANT_JOINED). DebateCreatedEvent zaten creatorId içeriyor — listener creator participant'ı bu event'tan oluşturabilir. Outbox pattern'de her transaction = 1 event kuralı ihlal ediliyor | CRITICAL |
| 2 | ON DELETE SET NULL — User silindiğinde 3 FK null olur: `debates.creator_id`, `debate_participants.user_id`, `votes.voter_id`. JPA entity chain call NPE riski: `debate.getCreator().getId()`, `participant.getUser().getId()`, `vote.getVoter().getId()`. Null guard eklenmeli veya soft-delete zorunlu kılınmalı | HIGH |
| 3 | ON DELETE SET NULL → orphan kayıt sorunu. User silindiğinde `debate_participants.user_id=NULL` olur; bu satır artık kimseyle ilişkili değil ama debate'te kalır. Aynı şekilde `votes.voter_id=NULL` olan oylar debate sonuçlarını etkilemeye devam eder. MongoDB projection'ları userId ile eşleştiği için bu orphan PG kayıtları ile MongoDB arasında tutarsızlık oluşur. Cleanup mekanizması (user silindiğinde ilgili participant/vote'ları da sil veya soft-delete) eklenmeli | HIGH |
| 4 | Partial unique index'ler `WHERE ... IS NOT NULL` ile tanımlı: `uq_debate_user ON debate_participants (debate_id, user_id) WHERE user_id IS NOT NULL` ve `uq_vote_per_user ON votes (debate_id, voter_id) WHERE voter_id IS NOT NULL`. Bu index'ler sadece NULL olmayan user_id/voter_id için benzersizlik sağlar. PostgreSQL'de NULL != NULL olduğu için aynı debate_id'de birden fazla user_id=NULL veya voter_id=NULL satırı olabilir — bu ON DELETE SET NULL sonrası orphan kayıtların birikmesine izin verir. Index tasarımı doğru (silinen user'ın eski participant/vote kayıtlarını tutmak istiyorsak), ama orphan birikimi için cleanup şart | HIGH |
| 5 | ON DELETE SET NULL — MongoDB sync tutarsızlığı. PG'de user silindiğinde `creator_id`, `user_id`, `voter_id` NULL olur ama MongoDB'de ilgili UserProfileDocument hâlâ mevcut ve DebateParticipantDocument/DebateSessionDocument'lar hâlâ userEmbed ile referans veriyor. Outbox event (USER_DELETED) MongoDB'den UserProfileDocument'ı silmeli + tüm embed referansları güncellemeli. Mevcut kodda bu event handler yok | HIGH |

### Eksik Test Kapsamı (HIGH / MEDIUM)

| # | Issue | Priority |
|---|-------|----------|
| 6 | Outbox zincir IT testleri eksik (PG → Mongo → Redis sync uçtan uca) | HIGH |
| 7 | Debate deletion cascade IT test: tüm MongoDB doc'ların silindiği doğrulanmalı | HIGH |
| 8 | User delete IT test: ON DELETE SET NULL sonrası null FK'lerin doğru şekilde handle edildiği doğrulanmalı | HIGH |
| 9 | Patch debate endpoint IT test yok | MEDIUM |
| 10 | Reaction endpoint IT test yok | MEDIUM |
| 11 | Approve endpoint artık body gerektiriyor (ParticipantApproveRequest) — IT test güncellenmeli | MEDIUM |
| 12 | Join IT test: side=OBSERVER assertion eksik | MEDIUM |

### Çözülen Testler

| # | Issue | Durum |
|---|-------|------|
| 13 | DebateControllerIT: TagNotFoundException — çözüldü (BaseIT.@BeforeEach'e tag seed data eklendi, TagNotFoundException fırlatma doğru davranış) | ✅ ÇÖZÜLDÜ |
| 14 | AuthenticationControllerIT: ACCOUNT_DISABLED 403→401 düzeltildi. UsernameNotFoundException handler eklendi → 401. `resendActivation_withNonexistentEmail_returns500` hâlâ 500 dönüyor (beklenen 401/404) | KISMEN ÇÖZÜLDÜ |

### Teknik Borç & Refactor (LOW)

| # | Issue | Priority |
|---|-------|----------|
| 15 | DocumentMapperTest kırık (Mappers.getMapper + @Builder conflict) | LOW |
| 16 | V6 seed data: `ON CONFLICT DO NOTHING` — `debate_participants` ve `votes` tabloları için partial unique index'ler (`WHERE user_id IS NOT NULL` / `WHERE voter_id IS NOT NULL`) ile standart `ON CONFLICT (debate_id, user_id)` uyumsuz olduğu için `ON CONFLICT DO NOTHING` kullanılıyor (PK üzerinden çakışma kontrolü). Bu durum seed data'yı idempotent yapmıyor: user silinip NULL olan satırlar varsa tekrar çalıştırma duplicate kayıt üretebilir | LOW |

---

## Roadmap

### Phase 0 — Infrastructure ✅
- [x] Spring Boot + Docker + PG + MongoDB + Redis + Flyway + MailDev
- [x] Global exception handler
- [x] Flyway migrations (V1-V6, enum cleanup V7+V8+V9 consolidated into V1)
- [x] MongoTemplate repositories + compound indexes
- [x] Domain-specific exception hierarchy
- [x] MongoSeeder + RedisSeeder

### Phase 1 — Authentication (PARTIALLY COMPLETE)
- [x] JWT auth + SecurityConfig + Email activation
- [x] Email/password change flows
- [x] Enabled check in authenticate()
- [ ] Refresh token + Logout

### Phase 2 — User Profile (PARTIALLY COMPLETE)
- [x] UserController + UserService + UserMapper
- [x] UserProfile endpoints
- [ ] Outbox event publish in UserService
- [ ] Password reset via email

### Phase 3 — Debate Core (COMPLETE)
- [x] 3.1-3.12 All debate features + unit + integration tests

### Phase 4 — Redis & Real-Time (IN PROGRESS)
- [x] Redis config (RedisTemplate + RedisProperties)
- [x] Cache DTOs: CachedLiveDebate, CachedParticipant, CachedUserProfile + CacheMapper
- [x] DebateCacheService: warmUp, live debate cache, vote INCR/DECR, getCachedParticipants, getCachedParticipant, getCachedLiveDebate
- [x] UserProfileCacheService: cacheProfile, getCachedProfile, isCached
- [x] PresenceService: heartbeat, online/offline
- [x] RateLimitService: sliding window (not wired)
- [x] RedisPublisher: pub/sub
- [x] RedisDebateCacheListener: 11 event handlers
- [x] RedisProfileCacheListener: profile invalidation
- [x] Removed RedisBroadcastListener (pub/sub unnecessary for single-server)
- [x] VoteCastEvent.previousSide fix
- [x] DebateFullException + capacity check
- [x] 3 GET endpoints (arguments, chat, participants)
- [x] Redis unit tests (24 tests: DebateCacheService 20, UserProfileCacheService 4+2)
- [x] BaseIT Redis container + testcontainers-redis
- [x] Participant cache strategy: Set tracks ACCEPTED only, Hash tracks all statuses
- [x] Status filter on GET participants
- [x] PARTICIPANT_DECLINED event + listener handler
- [x] TagNotFoundException (resolveTags only resolves existing tags)
- [x] Tag.usageCount increment on create/update/patch
- [x] VoteRequest side FOR/AGAINST validation
- [x] EventType.eventClass field refactor (no more EVENT_CLASS_MAP)
- [x] ParticipantInviteRequest null side → OBSERVER default
- [x] VoteService null side NPE fix
- [x] SyncErrorHandler — centralized error handling for all listeners
- [ ] Rate limit filter/interceptor
- [ ] WebSocket (STOMP) — deferred
- [ ] Cache warm-up ApplicationRunner

### Phase 5-8 — Spaces, Social, Media, Notifications (NOT STARTED)

---

## Agent Communication Rules

1. **Language:** Turkish
2. **Verification:** `./mvnw.cmd clean package -DskipTests` after changes
3. **Convention:** record DTO, Lombok, constructor injection, MapStruct
4. **No surprises:** No new dependencies without asking
5. **OutboxHelper:** All PG-First services use `publishAndSave()`
6. **Read = MongoDB:** All GET endpoints MongoDB aggregation pipeline
7. **MongoTemplate:** No `MongoRepository` extend, aggregation pipeline only
8. **Redis:** Manual cache management, no `@Cacheable`, Redis is never source of truth
9. **Participant Set:** Only ACCEPTED users, Hash tracks all statuses
10. **toResponse YASAK:** Use MapStruct mappers for DTO conversion
11. **Exception grouping:** Domain-specific handlers `@Order(1)`, catch-all `@Order()`
12. **Builder pattern:** Response DTOs and cache DTOs use `@Builder`, constructor forbidden