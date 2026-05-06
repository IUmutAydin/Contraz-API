# AGENTS.md — Debate App Project Rules

> This file defines the rules AI agents must follow when working with the project.
> Always base decisions on **actual code**, not on this document.

## Project Overview

Spring Boot 4.0.5 (Java 21) REST API. Debate-first social platform.
**Monorepo** structure with microservices sharing the same databases.

**Language: Turkish** — agents should respond in Turkish.

### Monorepo Structure

```
C:\Debate-App\                         ← git root (monorepo)
├── .env                               ← shared environment (DB creds, JWT secret, gateway secret)
├── docker-compose.yml                 ← all services (DB + gateway + auth + debate)
├── .opencode/                         ← agent config + skills
├── opencode.json
├── AGENTS.md                          ← this file
│
├── api-gateway/                       ← Spring Cloud Gateway (WebFlux) — port 8080
│   ├── pom.xml                        ← Spring Cloud 2025.1.x + JWT + Lombok
│   ├── Dockerfile
│   └── src/main/java/com/founder/gateway/
│       ├── GatewayApplication.java
│       ├── config/                    ← SecurityConfig (WebFlux), CorsConfig
│       ├── security/                  ← JwtService (token parsing only)
│       └── filter/                    ← JwtAuthenticationFilter (GlobalFilter)
│
├── debate-app/                        ← Debate + User microservice — port 8088
│   ├── pom.xml
│   ├── Dockerfile
│   └── src/main/java/com/founder/debateapp/
│       ├── controller/auth/           ← Auth endpoints (login, register, activate)
│       ├── controller/debate/         ← All debate endpoints
│       ├── controller/user/           ← User CRUD
│       ├── controller/presence/       ← Heartbeat + online users
│       ├── security/                  ← HeaderAuthFilter (X-Gateway-Secret + X-User-* headers)
│       └── ...
│
└── [future services]                  ← agentic-service, etc.
```

### Microservice Architecture

```
Client → API Gateway (:8080)
            │
            ├── /api/v1/auth/**      → Auth Service (debate-app, profile=auth) (:8081)
            ├── /api/v1/user/**      → Debate Service (debate-app, profile=debate) (:8088)
            ├── /api/v1/debates/**   → Debate Service (:8088)
            ├── /api/v1/presence/**  → Debate Service (:8088)
            └── /api/v1/agentic/**   → Agentic Service [future]
```

### Shared Infrastructure

All services share the same databases — no separate DB per service.

| Layer | Technology | Purpose |
|-------|-----------|---------|
| **Transactional / Source of Truth** | PostgreSQL 17 | Normalized relational data (shared) |
| **Read Store** | MongoDB 8 | Read-optimized document projections (shared) |
| **Hot Cache / Temporary State** | Redis 7 | Live debate cache, vote counts, participant tracking, presence, rate limiting (shared) |
| **Sync Mechanism** | Transactional Outbox + Scheduled Poller | PG → MongoDB projections (shared outbox_events table) |

### Data Flow

**Yol 1: PG-First** — Write → PG → Outbox → Listener → MongoDB + Redis
**Yol 2: Mongo-First** — Write → MongoDB directly (Chat, Argument, Reaction)
**Yol 3: Read** — All GET from MongoDB. Hot cache: Redis → miss → MongoDB/PG
**Yol 4: Redis-First** — Temporary state only (presence, rate limit). No PG/Mongo sync.
**Yol 5: Live Read** — LIVE debates: Redis cached participants + profiles (fallback to MongoDB for profiles)
**Yol 6: Gateway-First** — All external requests → Gateway → JWT validate → header enrichment → downstream service

### Authentication & Identity Flow

```
Client POST /api/v1/auth/authenticate
    → Gateway (public route, no JWT check)
        → Auth Service (validates credentials, generates JWT)
    → Client receives JWT

Client GET /api/v1/debates (with Bearer token)
    → Gateway JwtAuthenticationFilter:
        1. Validates JWT signature + expiration
        2. Extracts claims (subject=email, authorities=[roles])
        3. Adds headers: X-User-Id, X-User-Email, X-User-Roles, X-Gateway-Secret
    → Forwards to Debate Service
    → Debate Service HeaderAuthFilter:
        1. Verifies X-Gateway-Secret matches configured secret
        2. Reads X-User-Id, X-User-Email, X-User-Roles
        3. Creates UserPrincipal → sets SecurityContext
    → Controller uses @AuthenticationPrincipal UserPrincipal currentUser
```

### Security Layers (Defense-in-Depth)

| Layer | Mechanism | Purpose |
|-------|-----------|---------|
| **Network** | Docker internal network only | Downstream services (8081, 8088) expose no host ports |
| **Gateway Secret** | `X-Gateway-Secret` header | Downstream verifies secret before reading user headers |
| **JWT** | HMAC-SHA256, validated at gateway | Token integrity + expiration |
| **CORS** | Gateway CorsConfig | Origin control |

### Event Strategy (No Kafka)

**Redis Streams + Shared PG Outbox** — no message broker required.

- All services write to same `outbox_events` table in PG
- Any service can read and process outbox events
- Redis Streams used for real-time notifications between services (future)
- When agentic (Python/Node) services need data: they poll PG outbox or read directly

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
| Spring Boot | 4.0.5 | Framework (all services) |
| Spring Cloud | 2025.1.x | Gateway routing |
| Java | 21 | Language |
| PostgreSQL | 17 | Primary DB (write source of truth, shared) |
| MongoDB | 8 | Secondary DB (read store, shared) |
| Redis | 7 | Hot cache + temporary state (shared) |
| Flyway | managed | DB Migration (PG only) |
| Spring Security | 6+ | JWT auth (gateway) + Header auth (downstream) |
| MapStruct | 1.6.3 | DTO ↔ Entity mapping |
| Lombok | managed | Boilerplate |
| Testcontainers | managed | IT tests (PG + MongoDB + Redis) |

---

## Development Commands

```bash
# === API Gateway ===
cd api-gateway && mvn clean package -DskipTests              # Build gateway
cd api-gateway && mvn spring-boot:run                        # Run gateway (port 8080)

# === Debate App ===
cd debate-app && ./mvnw.cmd clean package -DskipTests        # Build debate service
cd debate-app && ./mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=dev  # Dev (port 8088)
cd debate-app && ./mvnw.cmd test -pl . -Dtest="!*IT"        # Unit tests only
cd debate-app && ./mvnw.cmd test -pl . -Dtest="*IT"          # Integration tests only

# === Docker (from monorepo root) ===
docker compose up -d                                          # All: PG + MongoDB + Redis + MailDev + Gateway + Services
docker compose up -d postgres redis mongodb mail-dev          # Infrastructure only (no services)
docker compose up -d api-gateway debate-app auth-service     # Services only

# === Database ===
cd debate-app && ./mvnw.cmd flyway:clean flyway:migrate      # Reset PG (dev only)
```

---

## Project Structure

```
# Monorepo root: C:\Debate-App\
├── .env                                    # Shared environment
├── docker-compose.yml                      # All services + DB
├── AGENTS.md                               # This file
├── opencode.json                           # OpenCode agent config
├── .opencode/                              # Skills + agents
│   └── skills/api-gateway/SKILL.md
├── docs/
│
├── api-gateway/                            # Spring Cloud Gateway (WebFlux)
│   ├── pom.xml                             # Spring Cloud 2025.1.x + JWT + Lombok
│   ├── Dockerfile
│   └── src/main/java/com/founder/gateway/
│       ├── GatewayApplication.java
│       ├── config/
│       │   ├── SecurityConfig.java         # WebFlux security, public + protected routes
│       │   └── CorsConfig.java             # CORS configuration
│       ├── security/
│       │   └── JwtService.java             # JWT parsing (no DB, no UserDetails)
│       └── filter/
│           └── JwtAuthenticationFilter.java # GlobalFilter: JWT → X-User-* headers
│
└── debate-app/                             # Debate + Auth microservice (Spring MVC)
    ├── pom.xml                             # Spring Boot 4.0.5
    ├── Dockerfile
    ├── mvnw / mvnw.cmd
    └── src/main/java/com/founder/debateapp/
        ├── config/
        │   ├── BeanConfig.java
        │   ├── MongoConfig.java
        │   ├── RedisConfig.java
        │   └── RedisProperties.java
        ├── controller/
        │   ├── auth/AuthenticationController.java
        │   ├── user/UserController.java
        │   ├── debate/
        │   │   ├── DebateController.java
        │   │   ├── DebateSessionController.java
        │   │   ├── DebateParticipantController.java
        │   │   ├── DebateVoteController.java
        │   │   ├── DebateActionController.java
        │   │   └── DebateChatController.java
        │   └── presence/PresenceController.java
        ├── document/
        │   ├── user/UserProfileDocument.java
        │   └── debate/
        │       ├── DebateSessionDocument.java
        │       ├── DebateParticipantDocument.java
        │       ├── DebateActionDocument.java
        │       ├── DebateChatDocument.java
        │       └── embed/
        ├── dto/
        │   ├── request/                     # Java records + Jakarta Validation
        │   └── response/                    # Java records + @Builder
        ├── entity/
        │   ├── BaseEntity.java
        │   ├── role/Role.java
        │   ├── user/                        # User, UserProfile, Token
        │   └── debate/                      # Debate, DebateParticipant, Vote, DebateOutcome, Tag
        │       └── outbox/                  # OutboxEvent, AggregateType, EventType
        ├── mapper/
        │   ├── UserMapper.java
        │   ├── DebateMapper.java
        │   ├── EventMapper.java
        │   ├── CacheMapper.java
        │   └── DocumentMapper.java
        ├── repository/
        │   ├── role/, user/, debate/, outbox/  # JPA repositories
        │   └── mongo/                          # MongoTemplate repositories
        ├── security/
        │   ├── SecurityConfig.java             # Header-based auth (future: header filter)
        │   ├── JwtService.java                 # JWT generation (for auth service)
        │   ├── JwtFilter.java                  # JWT filter (auth profile only)
        │   ├── UserDetailsServiceImpl.java     # UserDetailsService (auth profile only)
        │   └── HeaderAuthFilter.java           # [TODO] X-Gateway-Secret + X-User-* → UserPrincipal
        ├── service/
        │   ├── core/                           # PG-First services
        │   ├── document/                       # MongoDB services
        │   ├── redis/                          # Redis services + cache DTOs
        │   ├── query/                          # Read orchestration
        │   └── sync/                           # Event + listener + outbox
        ├── exception/
        └── seeder/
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
- **Gateway:** JWT validation (JwtAuthenticationFilter) + header enrichment (X-User-Id, X-User-Email, X-User-Roles, X-Gateway-Secret)
- **Downstream services:** HeaderAuthFilter verifies X-Gateway-Secret, reads X-User-* headers, creates UserPrincipal
- **Public:** `/auth/**` (gateway permits without JWT) — everything else requires JWT
- **Auth Service:** login, register, activate, resend — validates credentials, generates JWT (same PG `users` table)
- **No Kafka/RabbitMQ:** Shared PG outbox + Redis Streams for inter-service communication
- **No separate user DB:** All services share the same PG, MongoDB, Redis instances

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

### API Gateway (`api-gateway/`)

| File | Port | Profile | Notes |
|------|------|----|------|
| application.yml | 8080 | default | Routes + JWT config + gateway secret |
| application-dev.yml | 8080 | dev | Local service URLs + debug logging |

### Debate App (`debate-app/`)

| File | Port | Profile | Notes |
|------|------|----|------|
| application.yml | 8088 | dev (active) | Base config |
| application-dev.yml | — | dev | PG + MongoDB + Redis + Mail + JWT |
| application-prod.yml | — | prod | Environment variables |
| application-test.yml | — | test | Testcontainers |
| application-auth.yml | 8081 | auth | [TODO] Auth-only profile |
| application-debate.yml | 8088 | debate | [TODO] Debate-only profile |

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

### Phase 4.5 — API Gateway & Microservice Split (IN PROGRESS)
- [x] Monorepo structure (git root → C:\Debate-App\)
- [x] Shared config files moved to root (.env, docker-compose.yml, AGENTS.md, .opencode/)
- [x] API Gateway scaffold (Spring Cloud Gateway 2025.1.x + WebFlux)
- [x] JwtAuthenticationFilter (GlobalFilter) — JWT validate + header enrichment
- [x] JwtService (token parsing, no DB dependency)
- [x] SecurityConfig (WebFlux) — public routes + authenticated routes
- [x] CorsConfig — CORS for gateway
- [x] Docker Compose — internal networking (no host ports for downstream services)
- [x] Gateway secret (X-Gateway-Secret) — defense-in-depth
- [x] AGENTS.md updated with microservice strategy
- [x] API Gateway skill file (.opencode/skills/api-gateway/SKILL.md)
- [ ] Debate-app HeaderAuthFilter (read X-Gateway-Secret + X-User-* headers → UserPrincipal)
- [ ] Debate-app UserPrincipal record (replaces User entity as @AuthenticationPrincipal)
- [ ] Debate-app SecurityConfig refactor (header-based instead of JWT-based)
- [ ] Debate-app controller migration (@AuthenticationPrincipal User → UserPrincipal)
- [ ] Auth Service profile (application-auth.yml) — debate-app runs auth-only on port 8081
- [ ] Debate Service profile (application-debate.yml) — debate-app runs debate-only on port 8088
- [ ] Gateway routing test (unit + integration)

### Phase 5-8 — Spaces, Social, Media, Notifications, Agentic (NOT STARTED)

---

## Agent Communication Rules

1. **Language:** Turkish
2. **Verification:** Build relevant service after changes (`cd api-gateway && mvn clean package -DskipTests` or `cd debate-app && ./mvnw.cmd clean package -DskipTests`)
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
13. **Gateway:** JWT validation + header enrichment only. No business logic, no DB access
14. **Downstream auth:** Verify X-Gateway-Secret, read X-User-* headers, no JWT validation
15. **Shared DB:** All services share PG + MongoDB + Redis. No separate databases per service
16. **No Kafka:** Redis Streams + shared PG outbox for inter-service communication
17. **Monorepo:** All services in same git repo. Shared .env, docker-compose.yml, AGENTS.md