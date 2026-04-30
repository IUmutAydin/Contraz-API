# AGENTS.md — Debate App Project Rules

> This file defines the rules AI agents must follow when working with the project and
> describes the actual state of the codebase. There may be differences between the roadmap
> goals and the current implementation — always base decisions on **actual code**.

## Project Overview

Spring Boot 4.0.5 (Java 21) REST API. Users register, authenticate via JWT, and
participate in debate rooms. The long-term vision is an **X-like social platform** built on
a debate-first model — with communities, spaces, posts, and real-time chat.

**Language: Turkish** — agents should respond in Turkish.

### Architecture Vision

| Layer | Technology | Purpose |
|-------|-----------|---------|
| **Transactional / Source of Truth** | PostgreSQL 17 | Normalized relational data: users, debates, participants, votes, outcomes, outbox events |
| **Read Store / Document Store** | MongoDB 8 | Read-optimized projections: user profiles, debate sessions, participants, arguments, reactions, chat history |
| **Sync Mechanism** | Transactional Outbox + Scheduled Poller | PostgreSQL outbox → MongoDB projections |

**Data Flow:**

**Yol 1: PG-First (Debate, Participant, Vote, Outcome)**
Her yazma önce PostgreSQL'e gider. Aynı transaction içinde outbox event üretilir.
`@TransactionalEventListener(phase = AFTER_COMMIT)` listener'ları asenkron işler.

**Yol 2: Mongo-First (Chat, Argument, Reaction)**
Direkt MongoDB'ye yazılır. PG tablosu yoktur.

**Yol 3: Read (Tüm GET)**
Tüm okuma MongoDB üzerinden. İstisna: Auth (login, token validation) PG kullanır.

---

## Tech Stack

| Technology | Version | Usage |
|-----------|----------|----------|
| Spring Boot | 4.0.5 | Framework |
| Java | 21 | Language |
| Maven | — | Build |
| PostgreSQL | 17 | Primary DB (write source of truth) |
| MongoDB | 8 | Secondary DB (read store) |
| Flyway | managed | DB Migration — PostgreSQL only |
| Spring Security | 6+ | JWT auth |
| JJWT | 0.12.6 | Token generate/validate |
| MapStruct | 1.6.3 | DTO ↔ Entity mapping |
| Lombok | managed | Boilerplate |
| Jakarta Validation | managed | Request validation |
| Thymeleaf | managed | Email templates |
| SpringDoc OpenAPI | 3.0.2 | Swagger UI |
| Testcontainers | managed | Integration tests (PG + MongoDB) |
| MongoDB Testcontainers | managed | Embedded MongoDB for tests |

---

## Development Commands

```bash
./mvnw.cmd clean package -DskipTests          # Build
./mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=dev  # Dev server (port 8088)
./mvnw.cmd test                                # Run all tests
./mvnw.cmd test -pl . -Dtest="*IT"             # Run only integration tests
./mvnw.cmd test -pl . -Dtest="!*IT"            # Run only unit tests
docker compose up -d                           # PostgreSQL + MongoDB + MailDev
./mvnw.cmd flyway:clean flyway:migrate         # Reset PG (dev only)
```

---

## Project Structure (Current State)

```
src/main/java/com/founder/debateapp/
├── DebateAppApplication.java              # @EnableJpaAuditing @EnableMongoAuditing @EnableAsync @EnableScheduling
├── config/
│   ├── BeanConfig.java                    # DaoAuthenticationProvider, BCryptPasswordEncoder, ObjectMapper
│   └── MongoConfig.java                   # MongoDB connection config
│
├── controller/
│   ├── auth/AuthenticationController.java # register, authenticate, activate-account, resend-activation
│   ├── user/UserController.java           # /user/me + /user/me/profile + email/password change
│   └── debate/
│       ├── DebateController.java          # POST/PUT/PATCH/DELETE /debate
│       ├── DebateQueryController.java     # GET /debates + /debates/{id} + sub-resources
│       ├── DebateSessionController.java   # POST /debates/{id}/start|end|cancel
│       ├── DebateParticipantController.java
│       ├── DebateVoteController.java
│       ├── DebateActionController.java    # argument + reaction
│       └── DebateChatController.java
│
├── dto/
│   ├── request/auth/                      # AuthenticationRequest, RegistrationRequest
│   ├── request/user/                      # UserUpdateRequest, UserPatchRequest, etc.
│   ├── request/debate/                    # DebateCreate/Update/Patch, Argument, Reaction, Chat, Vote, Participant
│   ├── response/auth/                     # AuthenticationResponse
│   ├── response/user/                     # UserResponse, UserProfileResponse
│   └── response/debate/                   # DebateResponse, DebateListResponse, DebateDetailResponse, etc.
│
├── entity/
│   ├── BaseEntity.java                    # createdAt, updatedAt, deleted
│   ├── role/Role.java
│   ├── user/                              # User, UserProfile, Token, TokenType, TokenStatus
│   ├── debate/                            # Debate, DebateParticipant, Vote, DebateOutcome, Tag + all enums
│   └── outbox/                            # OutboxEvent, AggregateType, EventType
│
├── document/
│   ├── user/UserProfileDocument.java
│   └── debate/
│       ├── DebateSessionDocument.java     # compound indexes, deleted field
│       ├── DebateParticipantDocument.java # compound indexes on participants
│       ├── DebateActionDocument.java      # compound indexes on arguments + reactions
│       ├── DebateChatDocument.java        # compound indexes on messages
│       └── embed/                         # SessionEmbed, UserEmbed, ParticipantItem, EventItem, ArgumentItem, ReactionItem, MessageItem
│
├── mapper/
│   ├── UserMapper.java                    # User + UserProfile MapStruct
│   ├── DebateMapper.java                  # Debate entity MapStruct
│   ├── EventMapper.java                   # Entity → Event DTO MapStruct
│   └── DocumentMapper.java               # Document → Response DTO MapStruct
│
├── repository/
│   ├── role/RoleRepository.java
│   ├── user/                              # UserRepository, TokenRepository, UserProfileRepository
│   ├── debate/                            # DebateRepository, TagRepository, etc.
│   ├── outbox/OutboxEventRepository.java
│   └── mongo/                             # MongoTemplate repositories (NOT MongoRepository)
│       ├── DebateSessionMongoRepository.java   # search with dynamic criteria + pagination
│       ├── DebateParticipantMongoRepository.java  # aggregation: findParticipants, findActiveParticipant
│       ├── DebateActionMongoRepository.java    # aggregation: findArguments, findArgumentById
│       └── DebateChatMongoRepository.java     # aggregation: findMessages, findMessageById
│
├── security/
│   ├── SecurityConfig.java
│   ├── JwtFilter.java
│   ├── JwtService.java
│   └── UserDetailsServiceImpl.java
│
├── service/
│   ├── core/
│   │   ├── auth/AuthenticationService.java
│   │   ├── email/EmailService.java
│   │   ├── user/UserService.java
│   │   ├── debate/DebateService.java          # PG-First: CRUD + lifecycle
│   │   ├── participant/ParticipantService.java # PG-First: join/invite/accept/leave/kick
│   │   └── vote/VoteService.java              # PG-First: castVote
│   ├── document/
│   │   ├── user/UserProfileDocumentService.java
│   │   └── debate/
│   │       ├── SessionService.java            # DebateSessionDocument CRUD + search
│   │       ├── ParticipantDocumentService.java # DebateParticipantDocument CRUD + queries
│   │       ├── ArgumentService.java           # Mongo-First: add/update with auth checks
│   │       ├── ReactionService.java           # Mongo-First: add with auth checks
│   │       └── ChatService.java              # Mongo-First: send/edit/delete with access checks
│   └── sync/
│       ├── event/                             # 14 event record DTOs
│       ├── listener/
│       │   ├── UserSyncListener.java          # USER + PROFILE → MongoDB sync
│       │   └── DebateSyncListener.java        # DEBATE + PARTICIPANT + VOTE → MongoDB sync
│       └── outbox/
│           ├── OutboxHelper.java              # Shared publishAndSave() utility
│           └── OutboxProcessor.java           # Scheduled fallback poller
│
├── exception/
│   ├── handler/
│   │   ├── GlobalExceptionHandler.java   # Security + generic exceptions
│   │   ├── UserExceptionHandler.java     # Per-exception handler for user domain
│   │   ├── DebateExceptionHandler.java   # Per-exception handler for debate domain
│   │   ├── BusinessErrorCodes.java       # Error codes: 300-312 (user), 400-407 (debate)
│   │   └── ExceptionResponse.java        # Response wrapper DTO
│   └── error/
│       ├── OperationNotPermittedException.java
│       ├── user/                          # UserNotFoundException, UserAlreadyExistsException, etc.
│       └── debate/                        # DebateException (base), DebateNotFoundException, etc.
│
├── seeder/
│   └── MongoSeeder.java                  # Dev-only: syncs PG seed data → MongoDB
│
└── util/                                  # EMPTY
```

---

## Architecture Rules

### Layered Architecture
```
Write (PG-First):
  Controller → CoreService → PG Repository
                    ↓
                  Mapper (DTO ↔ Entity)
                    ↓
             OutboxHelper.publishAndSave() → OutboxEvent
                    ↓
             DebateSyncListener → DocumentService → MongoDB

Write (Mongo-First):
  Controller → DocumentService (ArgumentService, ReactionService, ChatService) → MongoDB

Read:
  Controller → DocumentService → MongoRepository (aggregation) → MongoDB
```

- Controller **never** accesses repository directly
- Controller **never** exposes entities (always use DTOs)
- Service layer contains business logic, uses mapper
- PG-First Service writes to PostgreSQL + outbox event via `OutboxHelper`
- Mongo-First Service writes directly to MongoDB with auth checks
- **Tüm read işlemleri MongoDB'den yapılır** — aggregation pipeline ile paging/sorting
- **Stream-based filtering YASAK** — tüm filtreleme/paging MongoDB aggregation ile yapılır

### Outbox Pattern
- `OutboxHelper.publishAndSave()` her PG-First serviste, PG write ile aynı transaction içinde
- `@TransactionalEventListener(phase = AFTER_COMMIT)` ile asenkron MongoDB'e sync
- `OutboxProcessor` scheduled fallback — kaçıran event'leri her 30s'de tekrar işler

### DTO Pattern
- Request: Java `record`, Jakarta Validation
- Response: Java `record`
- Mapping: **MapStruct** (DocumentMapper for document → response)

### Entity Rules
- `BaseEntity` → `createdAt` (Instant), `updatedAt` (Instant), `deleted` (boolean)
- ID: `Integer` + `GenerationType.IDENTITY`
- Soft delete: `deleted = true`
- `@Builder.Default` for collection fields

### MongoDB Rules
- **MongoTemplate** kullanılır — `MongoRepository` extend edilmez
- Konum: `repository/mongo/`
- Tüm filtreleme/paging **aggregation pipeline** ile — Java stream filtering YASAK
- Compound index'ler document sınıflarında tanımlanır

### Exception Handling
- 3 `@RestControllerAdvice` dosyası:
  - `GlobalExceptionHandler` — Security + generic (LockedException, Validation, etc.)
  - `UserExceptionHandler` — Her user exception için ayrı handler
  - `DebateExceptionHandler` — Her debate exception için ayrı handler + ortak `buildResponse()`
- Exceptionlar domain'e göre gruplandırılmış: `error/user/`, `error/debate/`
- Her exception `BusinessErrorCodes` referansı taşır → code + description + httpStatus

### Auth & Authorization
- `@AuthenticationPrincipal User currentUser` — user from JWT
- Public: `/auth/**`, Swagger paths — everything else requires authentication
- **Mongo-First yetki kontrolü:**
  - Argument/Reaction: LIVE check + participant check + OBSERVER engeli
  - Chat: Visibility bazlı access check (PUBLIC/INVITE_ONLY/PRIVATE)
  - Update/Delete: Ownership check

---

## API Endpoints

### Mevcut Endpoints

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
| POST | `/debate` | JWT | Create debate (PG + outbox) |
| PUT | `/debate/{id}` | JWT | Update debate (PG + outbox) |
| PATCH | `/debate/{id}` | JWT | Partial update (PG + outbox) |
| DELETE | `/debate/{id}` | JWT | Soft-delete (PG + outbox) |
| GET | `/debates` | JWT | List debates (MongoDB, paginated) |
| GET | `/debates/{id}` | JWT | Debate detail (MongoDB) |
| GET | `/debates/{id}/participants` | JWT | Participant list (MongoDB, paginated) |
| GET | `/debates/{id}/arguments` | JWT | Argument list (MongoDB, paginated) |
| GET | `/debates/{id}/chat` | JWT | Chat messages (MongoDB, paginated) |
| GET | `/debates/{id}/votes` | JWT | Vote counts (MongoDB) |
| POST | `/debates/{id}/start` | JWT | Start debate (creator only) |
| POST | `/debates/{id}/end` | JWT | End debate (creator only) |
| POST | `/debates/{id}/cancel` | JWT | Cancel debate (creator only) |
| POST | `/debates/{id}/join` | JWT | Join debate |
| POST | `/debates/{id}/invite` | JWT | Invite participant (creator only) |
| POST | `/debates/{id}/accept` | JWT | Accept invitation |
| POST | `/debates/{id}/decline` | JWT | Decline invitation |
| POST | `/debates/{id}/leave` | JWT | Leave debate |
| DELETE | `/debates/{id}/kick/{userId}` | JWT | Kick participant (creator only) |
| POST | `/debates/{id}/vote` | JWT | Cast vote |
| POST | `/debates/{id}/argument` | JWT | Add argument (participant only) |
| PUT | `/debates/{id}/argument/{argId}` | JWT | Update argument (owner only) |
| POST | `/debates/{id}/argument/{argId}/react` | JWT | Add reaction (participant only) |
| POST | `/debates/{id}/chat` | JWT | Send message |
| PUT | `/debates/{id}/chat/{msgId}` | JWT | Edit message (owner only) |
| DELETE | `/debates/{id}/chat/{msgId}` | JWT | Delete message (owner only) |

---

## Configuration

| File | Port | DB | Profile |
|------|------|----|----|
| application.yml | 8088 | — | dev (active) |
| application-dev.yml | — | localhost:5432/debate_app, ddl-auto: validate | flyway: enabled: true |
| application-prod.yml | — | env vars | ddl-auto: validate, flyway: enabled |

JWT dev secret: `u+qgOC7/7sHM+Ogi/g7Jl42YHAqB7ZXKhr56E5SE654=` (Base64 format)

---

## MongoDB Seed Strategy

**Problem:** PG seed data (V16) sadece PostgreSQL'e yazar. MongoDB boş kalır. Tüm read endpoint'ler çalışmaz.

**Çözüm:** `MongoSeeder` — dev profilinde çalışan ApplicationRunner.

**Konum:** `seeder/MongoSeeder.java`

**Çalışma mantığı:**
1. Uygulama başlarken çalışır (`@Profile("dev")`, `@ConditionalOnProperty`)
2. PG'deki veriyi okur → MongoDB projection'ları oluşturur (outbox event üretmeden)
3. DebateSessionDocument, DebateParticipantDocument için PG'den direkt sync
4. Mongo-first veriler (argument, reaction, chat) için test datası üretir
5. Idempotent: document zaten varsa skip eder

**Kapsam:**
- 8 debate session document
- 22 participant document (DebateParticipantDocument'e embed)
- LIVE debate'ler için argument + reaction test datası
- LIVE debate'ler için chat test datası
- COMPLETED debate'ler için argument + reaction geçmiş datası

---

## Test Strategy

### Yapı

```
src/test/java/com/founder/debateapp/
├── config/
│   └── TestcontainersConfig.java         # PG + MongoDB testcontainers
├── fixture/
│   ├── DebateFixture.java                # Test data builder for Debate entities
│   ├── UserFixture.java                 # Test data builder for User entities
│   └── DocumentFixture.java             # Test data builder for MongoDB documents
├── unit/
│   ├── service/
│   │   ├── ArgumentServiceTest.java
│   │   ├── ReactionServiceTest.java
│   │   ├── ChatServiceTest.java
│   │   ├── DebateServiceTest.java
│   │   ├── ParticipantServiceTest.java
│   │   └── VoteServiceTest.java
│   └── mapper/
│       └── DocumentMapperTest.java
├── integration/
│   ├── controller/
│   │   ├── DebateControllerIT.java
│   │   ├── DebateQueryControllerIT.java
│   │   ├── DebateSessionControllerIT.java
│   │   ├── DebateParticipantControllerIT.java
│   │   ├── DebateVoteControllerIT.java
│   │   ├── DebateActionControllerIT.java
│   │   └── DebateChatControllerIT.java
│   └── sync/
│       └── DebateSyncListenerIT.java
└── DebateAppApplicationTests.java
```

### Test Çeşitleri

**Unit Tests (`*Test.java`):**
- Mockito ile mock'lanmış dependency'ler
- Hızlı, izole, DB bağlantısı yok
- Service business logic testi
- Exception fırlatma testleri
- Mapper dönüşüm testleri

**Integration Tests (`*IT.java`):**
- Testcontainers: gerçek PG + MongoDB container
- `@SpringBootTest` + `@Testcontainers`
- Her test `@BeforeEach` ile temiz başlar
- Full HTTP request → response flow (MockMvc)
- Outbox sync listener testi
- MongoDB aggregation query testi

### Testcontainers Setup

```java
@Testcontainers
@SpringBootTest
abstract class BaseIT {
    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Container
    static MongoDBContainer mongo = new MongoDBContainer<>("mongo:8");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.data.mongodb.uri", mongo::getReplicaSetUrl);
    }
}
```

### Dependency (pom.xml)

```xml
<!-- Test -->
<dependency>
    <groupId>org.testcontainers</groupId>
    <artifactId>testcontainers</artifactId>
    <scope>test</scope>
</dependency>
<dependency>
    <groupId>org.testcontainers</groupId>
    <artifactId>postgresql</artifactId>
    <scope>test</scope>
</dependency>
<dependency>
    <groupId>org.testcontainers</groupId>
    <artifactId>mongodb</artifactId>
    <scope>test</scope>
</dependency>
```

### Test Coverage Hedefi

| Katman | Test Tipi | Coverage |
|--------|----------|----------|
| Service (Core) | Unit | Branch logic, exception, ownership check |
| Service (Document) | Unit + Integration | Auth check, aggregation, paging |
| Controller | Integration (IT) | Full HTTP flow, status codes, error responses |
| Sync Listener | Integration (IT) | Event → MongoDB projection |
| Mapper | Unit | DTO ↔ Entity ↔ Document conversion |

---

## Known Bugs & Technical Debt

| # | Issue | Priority |
|---|-------|----------|
| 1 | **Disabled user can login** (no enabled check) | HIGH |
| 2 | **UserProfile registration'da oluşturulmuyor** | CRITICAL |
| 3 | **USER/PROFILE outbox events publish edilmiyor** | CRITICAL |
| 4 | **Tag.usageCount hiç artmıyor** | MEDIUM |
| 5 | **deletePermanently() aynı soft-delete'i yapıyor** | LOW |
| 6 | CORS disabled | LOW |
| 7 | Email template says 15 min, code sets 10 min | LOW |
| 8 | `repository/Mongo*.java` eski dosyalar root'ta duruyor (silinmeli) | STRUCTURAL |

---

## Roadmap

### Phase 0 — Infrastructure ✅
- [x] Spring Boot + Docker + PG + MongoDB + Flyway + MailDev
- [x] Global exception handler (3 handler dosyası)
- [x] Flyway migrations (V1-V17)
- [x] MongoTemplate repositories + compound indexes
- [x] DocumentMapper (MapStruct)
- [x] Domain-specific exception hierarchy
- [x] MongoSeeder (ApplicationRunner)

### Phase 1 — Authentication (PARTIALLY COMPLETE)
- [x] JWT auth + SecurityConfig + Email activation
- [x] Email/password change flows
- [ ] Enabled check in authenticate()
- [ ] Refresh token mechanism
- [ ] Logout endpoint
- [x] Auth tests (#8 disabled user bug)

### Phase 2 — User Profile (PARTIALLY COMPLETE)
- [x] UserController + UserService + UserMapper
- [x] UserProfile endpoints
- [x] User outbox events + MongoDB sync (listener mevcut, servislerde publish eksik)
- [ ] Outbox event publish in UserService
- [ ] Password reset via email

### Phase 3 — Debate Core (COMPLETE)
- [x] 3.1 Debate CRUD (PG-First + MongoDB sync)
- [x] 3.2 Session Lifecycle (start/end/cancel)
- [x] 3.3 Participant System (join/invite/accept/leave/kick)
- [x] 3.4 Vote System (castVote)
- [x] 3.5 Argument System (Mongo-First, auth checks)
- [x] 3.6 Reaction System (Mongo-First, auth checks)
- [x] 3.7 Chat System (Mongo-First, access checks)
- [x] 3.8 Read API + MongoDB Aggregation Paging
- [x] 3.9 Controllers (7 kategorize controller)
- [ ] 3.10 Unit Tests
- [ ] 3.11 Integration Tests

### Phase 4 — Redis & Real-Time (DEFERRED)
- [ ] Redis config + cache services
- [ ] WebSocket/SSE infrastructure
- [ ] Rate limiting

### Phase 5-8 — Spaces, Social, Media, Notifications (NOT STARTED)

---

## Agent Communication Rules

1. **Language:** Turkish
2. **Brevity:** Produce solutions directly
3. **Verification:** `./mvnw.cmd clean package -DskipTests` after every change
4. **Convention:** record DTO, Lombok, constructor injection, MapStruct
5. **No surprises:** No new dependencies without asking
6. **Roadmap awareness:** Check before adding features
7. **Bug awareness:** Check known bugs list
8. **Multi-listener:** Her event birden fazla listener dinleyebilir
9. **OutboxHelper:** Tüm PG-First servisler `OutboxHelper.publishAndSave()` kullanır
10. **Read = MongoDB:** Tüm GET endpoint'leri MongoDB aggregation pipeline ile
11. **MongoTemplate:** `MongoRepository` extend edilmez, aggregation pipeline kullanılır
12. **Stream filtering YASAK:** Filtreleme/paging MongoDB'de yapılır, Java stream ile değil
13. **Exception grouping:** Domain'e göre `error/user/` ve `error/debate/` altında, her biri için ayrı handler
