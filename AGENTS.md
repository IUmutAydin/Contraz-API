# AGENTS.md — Debate App Microservices

> This file defines the rules AI agents must follow when working with the project.
> Always base decisions on **actual code**, not on this document.
> **Language: Turkish** — agents should respond in Turkish.

---

## Project Overview

Spring Boot 4.0.5 (Java 21) mikroservis mimarisi. Monorepo yapısı.

### Monorepo Structure

```
C:\Debate-App\                         ← git root
├── .env                               ← shared environment variables
├── docker-compose.yml                 ← all services + infrastructure
├── .opencode/                         ← agent config + skills
├── opencode.json
├── AGENTS.md                          ← this file
│
├── config-server/                     ← Spring Cloud Config Server (port 8888)
│   └── src/main/resources/configs/    ← shared configs for all services
│
├── api-gateway/                       ← Spring Cloud Gateway WebFlux (port 8080)
│   └── src/main/java/com/founder/gateway/
│       ├── config/                    ← SecurityConfig, CorsConfig
│       ├── security/                  ← JwtService
│       └── filter/                    ← JwtAuthenticationFilter
│
├── user-service/                      ← User/Auth microservice (port 8081)
│   └── src/main/java/com/founder/userservice/
│       ├── controller/                ← AuthenticationController, UserController
│       ├── entity/                    ← User, UserProfile, Token, Role
│       ├── security/                  ← JwtService, JwtFilter, SecurityConfig, UserDetailsServiceImpl
│       ├── service/                   ← AuthenticationService, UserService, EmailService
│       ├── kafka/                     ← UserEventProducer + event records
│       ├── mapper/                    ← UserMapper (MapStruct)
│       └── repository/               ← JPA repositories (User, Token, UserProfile, Role)
│
└── debate-service/                    ← Debate microservice (port 8088)
    └── src/main/java/com/founder/debateapp/
        ├── config/                    ← BeanConfig, MongoConfig, RedisConfig, RedisProperties
        ├── controller/
        │   ├── debate/                ← All debate endpoints
        │   └── presence/              ← Heartbeat + online users
        ├── document/                  ← MongoDB documents
        ├── dto/                       ← Request (records) + Response (@Builder records)
        ├── entity/                    ← JPA entities (debate domain only)
        ├── exception/                 ← Domain-specific exception hierarchy
        ├── mapper/                    ← MapStruct mappers
        ├── repository/
        │   ├── debate/                ← JPA repositories
        │   ├── outbox/                ← OutboxEventRepository
        │   └── mongo/                 ← MongoTemplate repositories
        ├── security/                  ← HeaderAuthFilter, UserPrincipal, SecurityConfig
        └── service/
            ├── core/                  ← PG-First services (Debate, Participant, Vote)
            ├── document/              ← MongoDB services (Argument, Chat, Reaction, Session)
            ├── redis/                 ← Redis cache + presence services
            ├── query/                 ← Read orchestration (DebateQueryService)
            └── sync/                  ← Outbox + listeners (PG → MongoDB + Redis)
```

---

## Microservice Architecture

```
Client → API Gateway (:8080) — JWT validation + header enrichment
            │
            ├── /api/v1/auth/**, /api/v1/user/**  → User Service (:8081)
            ├── /api/v1/debates/**, /api/v1/presence/**  → Debate Service (:8088)
            └── /api/v1/agentic/**                  → [future]
```

### Service Responsibilities

| Service | Port | Owns | Database |
|---------|------|------|----------|
| **config-server** | 8888 | Shared configuration (native) | None |
| **eureka-server** | 8761 | Service discovery | None |
| **api-gateway** | 8080 | JWT validation, header enrichment, routing | None |
| **user-service** | 8081 | Auth, user CRUD, profile, email | PostgreSQL (`user_db`) |
| **debate-service** | 8088 | Debate, participant, vote, chat, argument, presence | PostgreSQL (`debate_db`) + MongoDB + Redis |

### Shared Infrastructure

| Layer | Technology | Used By |
|-------|-----------|---------|
| **Transactional** | PostgreSQL 17 | user-service (own instance), debate-service (own instance) |
| **Read Store** | MongoDB 7.0 | debate-service only |
| **Cache + Temp State** | Redis 7 | debate-service only |
| **Message Broker** | Kafka | user-service (producer), debate-service (consumer) |
| **Config** | Spring Cloud Config (native) | All services |
| **Discovery** | Eureka (Netflix) | All services |

---

## Authentication & Identity Flow

```
Client POST /api/v1/auth/authenticate
    → Gateway (public route, no JWT check, forwards as-is)
        → User Service (validates credentials, generates JWT)
    → Client receives JWT

Client GET /api/v1/debates (with Bearer token)
    → Gateway JwtAuthenticationFilter:
        1. Validates JWT signature + expiration
        2. Extracts claims (subject=email, userId, authorities)
        3. Adds headers: X-User-Id, X-User-Email, X-User-Roles, X-Gateway-Secret
    → Forwards to downstream service
    → Downstream HeaderAuthFilter (user-service AND debate-service):
        1. Verifies X-Gateway-Secret matches configured secret
        2. Reads X-User-Id, X-User-Email, X-User-Roles
        3. Creates UserPrincipal → sets SecurityContext
    → Controller uses @AuthenticationPrincipal UserPrincipal currentUser
```

### Security Layers

| Layer | Mechanism | Purpose |
|-------|-----------|---------|
| **Network** | Docker internal network only | Downstream services expose no host ports |
| **Gateway Secret** | `X-Gateway-Secret` header | Downstream verifies before reading user headers |
| **JWT** | HMAC-SHA256, validated at gateway only | Token integrity + expiration |
| **CORS** | Gateway CorsConfig | Origin control |

### JwtService Distribution

| Servis | JwtService | Amacı |
|--------|-----------|-------|
| **api-gateway** | ✅ var | JWT validate + claim extraction (header enrichment) |
| **user-service** | ✅ var | JWT **generation** (register/authenticate) |
| **debate-service** | ❌ silinecek | HeaderAuthFilter JWT bilmiyor, gereksiz |

### Downstream Auth (Header Pattern)

Her iki downstream servis de **HeaderAuthFilter** kullanır:
1. `X-Gateway-Secret` doğrulanır
2. `X-User-Id`, `X-User-Email`, `X-User-Roles` header'larından `UserPrincipal` oluşturulur
3. Controller `@AuthenticationPrincipal UserPrincipal currentUser` ile kullanır

---

## Inter-Service Communication

### Kafka Topics

| Topic | Producer | Consumer | Events |
|-------|----------|----------|--------|
| `user.events` | user-service | debate-service | UserCreated, UserUpdated, ProfileUpdated, UserDeleted |
| `debate.events` | [future] | [future] | Reserved for future debate-to-user events |

### User Event Flow

```
User Service                                    Debate Service
┌─────────────────────┐                         ┌──────────────────────────────────┐
│ PG: users, profiles, │                         │ PG: debates, participants, votes  │
│     roles, tokens    │                         │     (userId = plain Integer,      │
│                      │   Kafka user.events     │      NO FK to users table)        │
│ UserCreatedEvent ────┼────────────────────────→│ MongoDB: UserProfileDocument      │
│ UserUpdatedEvent ────┼────────────────────────→│   (userId, username, firstName,   │
│ ProfileUpdatedEvent ─┼────────────────────────→│    lastName, avatarUrl)           │
│ UserDeletedEvent ────┼────────────────────────→│ Redis: CachedUserProfile          │
└─────────────────────┘                         └──────────────────────────────────┘
```

### Debate-Service Internal Sync (Outbox Pattern)

```
Write → PG → OutboxEvent → @TransactionalEventListener(AFTER_COMMIT)
                              ├── MongoDebateSessionListener  → MongoDB
                              ├── MongoParticipantListener    → MongoDB
                              ├── RedisDebateCacheListener    → Redis
                              └── RedisBroadcastListener      → Redis pub/sub
```

---

## Data Flow Rules

| Yol | Pattern | Servis |
|-----|---------|--------|
| **Yol 1** | Write → PG → Outbox → Listener → MongoDB + Redis | debate-service (internal) |
| **Yol 2** | Write → MongoDB directly | debate-service (Chat, Argument, Reaction) |
| **Yol 3** | Read → All GET from MongoDB | debate-service (DebateQueryService) |
| **Yol 4** | Read → Redis → miss → MongoDB/PG | debate-service (hot cache) |
| **Yol 5** | Write → PG → Kafka publish | user-service |
| **Yol 6** | Read → Kafka consume → MongoDB/Redis update | debate-service (consumer) |

---

## Tech Stack

| Technology | Version | Usage |
|-----------|----------|----------|
| Spring Boot | 4.0.5 | Framework (all services) |
| Spring Cloud | 2025.1.1 | Gateway routing + Config server |
| Java | 21 | Language |
| PostgreSQL | 17 | Primary DB (separate instance per service) |
| MongoDB | 7.0 | Read store (debate-service only) |
| Redis | 7 | Cache + presence (debate-service only) |
| Kafka | 7.6.1 (Confluent) | Inter-service messaging |
| Flyway | managed | DB Migration (PG only) |
| Spring Security | 6+ | JWT auth (gateway) + Header auth (downstream) |
| MapStruct | 1.6.3 | DTO ↔ Entity mapping |
| Lombok | managed | Boilerplate |
| Testcontainers | 1.20.4 | Integration tests |
| Thymeleaf | managed | Email templates (user-service) |
| jjwt | 0.12.6 | JWT library |

---

## Development Commands

```bash
# === Config Server ===
cd config-server && mvn clean package -DskipTests -B

# === API Gateway ===
cd api-gateway && mvn clean package -DskipTests -B

# === User Service ===
cd user-service && ./mvnw.cmd clean package -DskipTests -B
cd user-service && ./mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=dev

# === Debate Service ===
cd debate-service && ./mvnw.cmd clean package -DskipTests -B
cd debate-service && ./mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=dev

# === Docker (from monorepo root) ===
docker compose up -d postgres-user postgres-debate redis mongodb kafka zookeeper mail-dev
docker compose up -d config-server
docker compose up -d api-gateway user-service debate-service

# === Database ===
cd debate-service && ./mvnw.cmd flyway:clean flyway:migrate      # Reset debate DB (dev only)
cd user-service && ./mvnw.cmd flyway:clean flyway:migrate         # Reset user DB (dev only)
```

---

## API Endpoints

Base path: `/api/v1`

### User Service (port 8081)

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| POST | `/auth/register` | Public | Register |
| POST | `/auth/authenticate` | Public | Login |
| GET | `/auth/activate-account` | Public | Activate |
| POST | `/auth/resend-activation` | Public | Resend activation |
| GET | `/user/me` | JWT | Get user info |
| PUT | `/user/me` | JWT | Update user |
| PATCH | `/user/me` | JWT | Partial update |
| DELETE | `/user/me` | JWT | Soft-delete account |
| POST | `/user/me/change-email` | JWT | Request email change |
| POST | `/user/me/confirm-email` | JWT | Confirm email change |
| POST | `/user/me/change-password` | JWT | Request password change |
| POST | `/user/me/confirm-password` | JWT | Confirm password change |

### Debate Service (port 8088)

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| POST | `/debate` | Header | Create debate |
| PUT | `/debate/{id}` | Header | Update debate |
| PATCH | `/debate/{id}` | Header | Partial update |
| DELETE | `/debate/{id}` | Header | Soft-delete |
| GET | `/debates` | Header | List (paginated, filtered) |
| GET | `/debates/{id}` | Header | Detail |
| GET | `/debates/live` | Header | Live debates (Redis cached) |
| GET | `/debates/{id}/participants` | Header | Participants (?status= filter) |
| GET | `/debates/{id}/participants/live` | Header | Live participants (Redis) |
| GET | `/debates/{id}/arguments` | Header | Arguments |
| GET | `/debates/{id}/chat` | Header | Chat messages |
| GET | `/debates/{id}/votes` | Header | Vote counts |
| POST | `/debates/{id}/start` | Header | Start debate |
| POST | `/debates/{id}/end` | Header | End debate |
| POST | `/debates/{id}/cancel` | Header | Cancel debate |
| POST | `/debates/{id}/join` | Header | Join (OBSERVER side + PARTICIPANT role) |
| POST | `/debates/{id}/invite` | Header | Invite (side specified by inviter) |
| POST | `/debates/{id}/accept` | Header | Accept |
| POST | `/debates/{id}/approve/{userId}` | Header | Approve (body: side) |
| POST | `/debates/{id}/decline` | Header | Decline |
| POST | `/debates/{id}/leave` | Header | Leave |
| DELETE | `/debates/{id}/kick/{userId}` | Header | Kick |
| POST | `/debates/{id}/moderator/{userId}` | Header | Assign moderator |
| DELETE | `/debates/{id}/moderator/{userId}` | Header | Remove moderator |
| POST | `/debates/{id}/vote` | Header | Cast vote |
| POST | `/debates/{id}/argument` | Header | Add argument |
| PUT | `/debates/{id}/argument/{argId}` | Header | Update argument |
| POST | `/debates/{id}/argument/{argId}/react` | Header | Add reaction |
| POST | `/debates/{id}/chat` | Header | Send message |
| PUT | `/debates/{id}/chat/{msgId}` | Header | Edit message |
| DELETE | `/debates/{id}/chat/{msgId}` | Header | Delete message |
| PATCH | `/debates/{id}/side/{userId}` | Header | Change side |
| POST | `/presence/heartbeat` | Header | Heartbeat |
| GET | `/presence/online` | Header | Online users |

---

## Architecture Rules

### Controller Rules
- Controller **never** accesses repository directly
- Controller **never** exposes entities (always use DTOs)
- Read endpoints delegate to `DebateQueryService` or document services
- Both downstream services use `@AuthenticationPrincipal UserPrincipal currentUser`
- api-gateway has no controllers (WebFlux filter-based)

### Service Rules
- PG-First Service: writes to PG + outbox event via `OutboxHelper`
- Mongo-First Service: writes directly to MongoDB
- Redis Service: only cache + temporary state, **never** source of truth
- `DebateQueryService`: orchestrates Redis → MongoDB reads

### Cross-Service Data Rules
- **Cross-service FK YASAK** — debate-service stores `creatorId`, `userId`, `voterId` as plain `Integer` columns
- debate-service MongoDB stores `UserEmbed` projections, updated via Kafka consumer
- debate-service Redis stores `CachedUserProfile`, updated via Kafka consumer
- user-service is the **source of truth** for all user data
- debate-service holds **read-only projections** of user data

### Outbox Pattern (debate-service internal)
- `OutboxHelper.publishAndSave()` in every PG-First service, same transaction
- `@TransactionalEventListener(phase = AFTER_COMMIT)` for async MongoDB/Redis sync
- `OutboxProcessor` scheduled fallback every 30s

### DTO & Mapping Rules
- Request: Java `record`, Jakarta Validation
- Response: Java `record`, `@Builder`
- Mapping: **MapStruct** — never manual response mapping (`toResponse()` YASAK)
- Cache DTO: Java `record`, `@Builder`, `toMap()`/`fromMap(Map<String,String>)` for Redis hash conversion

### Entity Rules
- `BaseEntity` → `createdAt`, `updatedAt`, `deleted`
- ID: `Integer` + `GenerationType.IDENTITY`
- Soft delete: `deleted = true`
- user-service `User` implements `UserDetails`
- debate-service has NO User entity — uses `UserPrincipal` record from security headers

### MongoDB Rules
- **MongoTemplate** only — `MongoRepository` extend edilmez
- All filtering/paging via **aggregation pipeline** — Java stream filtering YASAK

### Redis Rules
- **RedisTemplate** with JSON serializer for values, String for keys
- No `@Cacheable` — manual cache management via service classes
- Redis is **never** source of truth
- Key TTL: cache 2h, presence 60s

### Kafka Rules
- user-service **producer only** — publishes to `user.events`
- debate-service **consumer only** — consumes `user.events` → updates MongoDB/Redis
- Event records: Java records, serialized as JSON
- Key: `userId.toString()`

### Exception Handling
- `GlobalExceptionHandler` — `@Order()` (catch-all)
- `UserExceptionHandler` — `@Order(1)` (user domain)
- `DebateExceptionHandler` — `@Order(1)` (debate domain)
- Domain handlers run **before** catch-all

### Config Server Rules
- All service configs in `config-server/src/main/resources/configs/`
- `application.yml` — shared config (Kafka, JWT, gateway secret, MongoDB/Redis hosts)
- `{service-name}.yml` — service-specific config (port, DB, Flyway, etc.)
- Services import config via `spring.config.import: configserver:${CONFIG_SERVER_URL}`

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
| **ParticipantJoined** (PUBLIC → ACCEPTED) | ✅ write side/role/status | ✅ add userId |
| **ParticipantAccepted** (INVITE_ONLY → ACCEPTED) | ✅ write side/role/status | ✅ add userId |
| **ParticipantJoinRequested** (INVITE_ONLY) | ✅ write side/role/status | ❌ no Set add |
| **ParticipantInvited** (INVITE_ONLY) | ✅ write side/role/status | ❌ no Set add |
| **ParticipantLeft** | ✅ update status=LEFT | ✅ remove userId |
| **ParticipantKicked** | ✅ update status=KICKED | ✅ remove userId |
| **SideChanged** | ✅ update side field | — |
| **ModeratorAssigned/Removed** | ✅ update role field | — |

---

## Flyway Migrations

### user-service (`user_db`)

| Version | File | Content |
|---------|------|---------|
| V1 | `create_enums.sql` | `token_type`, `token_status` |
| V2 | `create_tables.sql` | `role`, `users`, `user_role`, `tokens` |
| V3 | `create_user_profiles.sql` | `user_profiles` |

### debate-service (`debate_db`)

| Version | File | Content |
|---------|------|---------|
| V1 | `create_enums.sql` | 9 enums (debate_status, debate_format, participant_side, event_type, etc.) |
| V2 | `create_tables.sql` | `tags`, `debates`, `debate_tags`, `debate_participants`, `votes`, `debate_outcomes` |
| V3 | `create_outbox_events.sql` | `outbox_events` |
| V4 | `seed_data.sql` | 15 tags, 12 debates, 35 participants, 35 votes, 4 outcomes |

---

## Test Strategy

### Unit Tests (`*Test.java`)

Mockito + JUnit 5. No DB. AAA pattern with `// given/when/then`.

```
# user-service
src/test/java/.../unit/
├── service/
│   ├── AuthenticationServiceTest.java
│   ├── UserServiceTest.java
│   └── JwtServiceTest.java
└── mapper/
    └── UserMapperTest.java

# debate-service
src/test/java/.../unit/
├── service/
│   ├── DebateServiceTest.java
│   ├── ParticipantServiceTest.java
│   ├── VoteServiceTest.java
│   ├── ArgumentServiceTest.java
│   ├── ChatServiceTest.java
│   ├── ReactionServiceTest.java
│   ├── DebateCacheServiceTest.java
│   ├── UserProfileCacheServiceTest.java
│   ├── PresenceServiceTest.java
│   └── OutboxHelperTest.java / OutboxProcessorTest.java
└── mapper/
    └── DocumentMapperTest.java
```

### Integration Tests (`*IT.java`)

Testcontainers. `BaseIT` manages containers, cleanup, auth.

```
# user-service
src/test/java/.../integration/controller/
├── AuthenticationControllerIT.java
└── UserControllerIT.java

# debate-service
src/test/java/.../integration/controller/
├── DebateControllerIT.java
├── DebateSessionControllerIT.java
├── DebateParticipantControllerIT.java
├── DebateVoteControllerIT.java
├── DebateActionControllerIT.java
├── DebateChatControllerIT.java
└── PresenceControllerIT.java
```

---

## Roadmap

### Phase 0 — Infrastructure ✅
- [x] Spring Boot + Docker + PG + MongoDB + Redis + Flyway + MailDev
- [x] Kafka + Zookeeper entegrasyonu
- [x] Config Server (Spring Cloud Config)
- [x] API Gateway (JWT validation + header enrichment)
- [x] Global exception handler
- [x] Flyway migrations (temiz V1-V4)
- [x] Domain-specific exception hierarchy

### Phase 1 — User Service (COMPLETE)
- [x] JWT auth + SecurityConfig + Email activation
- [x] Email/password change flows
- [x] User CRUD + profile management
- [x] Kafka UserEventProducer (UserCreated, UserUpdated, ProfileUpdated, UserDeleted)
- [ ] Refresh token + Logout
- [ ] Password reset via email
- [ ] Unit + Integration tests

### Phase 2 — Debate Service Core (COMPLETE)
- [x] Debate CRUD (create, update, patch, delete, list, detail)
- [x] Session lifecycle (start, end, cancel)
- [x] Participant management (join, invite, accept, approve, decline, leave, kick, moderator, side change)
- [x] Vote casting + vote counts
- [x] Arguments + reactions (Mongo-First)
- [x] Chat messages (Mongo-First)
- [x] Presence (heartbeat, online users)
- [x] Outbox pattern (PG → MongoDB + Redis)
- [x] Redis cache strategy (debate, participants, votes, profiles)
- [x] Cross-service FK removal (Integer columns only)
- [x] HeaderAuthFilter (X-Gateway-Secret + X-User-* headers)
- [x] Kafka consumer for user events (PARTIAL — needs implementation)
- [ ] Rate limit filter/interceptor
- [ ] WebSocket (STOMP)

### Phase 3 — Testing (IN PROGRESS)
- [ ] user-service unit tests (AuthenticationService, UserService, JwtService)
- [ ] user-service integration tests (AuthenticationControllerIT, UserControllerIT)
- [ ] debate-service unit tests (all services)
- [ ] debate-service integration tests (all controllers)
- [ ] Kafka consumer IT tests

### Phase 4-8 — Spaces, Social, Media, Notifications, Agentic (NOT STARTED)

---

## Known Issues

| # | Issue | Priority |
|---|-------|----------|
| 1 | debate-service Kafka consumer henüz implement edilmedi — user-service'ten gelen event'ler dinlenip MongoDB/Redis güncellenmeli | HIGH |
| 2 | debate-service DebateService.create() tek transaction'da 2 outbox event fırlatıyor (DEBATE_CREATED + PARTICIPANT_JOINED). Creator participant'ı listener'da oluşturulabilir | MEDIUM |
| 3 | debate-service'te user exception class'ları mevcut (UserNotFoundException vs.) — Kafka consumer ve document service'ler için gerekli ama清理 olabilir | LOW |
| 4 | RateLimitService implement edilmiş ama wired değil | LOW |
| 5 | RedisBroadcastListener pub/sub yapıyor ama tek server için gereksiz | LOW |

---

## Agent Communication Rules

1. **Language:** Turkish
2. **Verification:** Build relevant service after changes (`cd debate-service && ./mvnw.cmd clean package -DskipTests -B`)
3. **Convention:** record DTO, Lombok, constructor injection, MapStruct
4. **No surprises:** No new dependencies without asking
5. **OutboxHelper:** All PG-First services use `publishAndSave()`
6. **Read = MongoDB:** All GET endpoints MongoDB aggregation pipeline
7. **MongoTemplate:** No `MongoRepository` extend, aggregation pipeline only
8. **Redis:** Manual cache management, no `@Cacheable`, never source of truth
9. **Kafka:** user-service producer, debate-service consumer, JSON serialization
10. **No cross-service FK:** debate-service stores plain Integer userId
11. **toResponse YASAK:** Use MapStruct mappers for DTO conversion
12. **Exception grouping:** Domain-specific handlers `@Order(1)`, catch-all `@Order()`
13. **Builder pattern:** Response DTOs and cache DTOs use `@Builder`
14. **Gateway:** JWT validation + header enrichment only. No business logic, no DB access
15. **Downstream auth:** Verify X-Gateway-Secret, read X-User-* headers, no JWT validation
16. **Separate DBs:** Each service has its own PostgreSQL instance. No shared PG
17. **Config Server:** All configs in config-server, services import via `spring.config.import`
18. **No comments** in code unless explicitly requested
