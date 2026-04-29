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

**Data Flow — İki Yazma Yolu + Bir Okuma Yolu:**

**Yol 1: PG-First (Transactional — Debate, Participant, Vote, Outcome)**
Her yazma önce PostgreSQL'e gider. Aynı transaction içinde outbox event üretilir.
`@TransactionalEventListener(phase = AFTER_COMMIT)` listener'ları asenkron işler:
1. **OutboxSyncListener** → MongoDB projection sync (kalıcı)
2. **(Future) WebSocket listener** → gerçek zamanlı client push

**Yol 2: Mongo-First (Document — Chat, Argument, Reaction)**
Bu veriler PostgreSQL'de tablo yoktur. Direkt MongoDB'ye yazılır.

**Yol 3: Read (Tüm okuma işlemleri)**
Tüm okuma (GET) istekleri MongoDB üzerinden sağlanır. PostgreSQL sadece yazma (write) için kullanılır.
- Debate reads → `DebateSessionDocument`
- User profile reads → `UserProfileDocument`
- Participant reads → `DebateParticipantDocument`
- Argument/Reaction reads → `DebateActionDocument`
- Chat reads → `DebateChatDocument`
- **İstisna:** Auth işlemleri (login, token validation) PostgreSQL User entity'sini kullanır

```
Write — PG-First (Debate, Participant, Vote, Outcome):
  Controller → Service → PG write + OutboxEvent
                              ↓ @TransactionalEventListener
                    ┌─────────────────┐
                    │ OutboxSyncListener │ → MongoDB projection
                    └─────────────────┘

Write — Mongo-First (Chat, Argument, Reaction):
  Controller → Service → MongoDB write directly

Read (Tüm GET istekleri):
  Controller → Service → MongoDB Document Service → MongoDB
```

---

## Tech Stack

| Technology | Version | Usage |
|-----------|----------|----------|
| Spring Boot | 4.0.5 | Framework |
| Java | 21 | Language |
| Maven | — | Build |
| PostgreSQL | 17 | Primary DB (transactional write source of truth) |
| MongoDB | 8 | Secondary DB (read-optimized projections) |
| Flyway | managed | DB Migration (dev + prod) — PostgreSQL only |
| Spring Security | 6+ | JWT auth |
| JJWT | 0.12.6 | Token generate/validate |
| MapStruct | 1.6.3 | DTO ↔ Entity mapping |
| Lombok | managed | Boilerplate |
| Jakarta Validation | managed | Request validation |
| Thymeleaf | managed | Email templates |
| SpringDoc OpenAPI | 3.0.2 | Swagger UI |

---

## Development Commands

```bash
./mvnw.cmd clean package -DskipTests          # Build
./mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=dev  # Dev server (port 8088)
./mvnw.cmd test                                # Test
docker compose up -d                        # PostgreSQL + Redis + MongoDB + MailDev
```

---

## Project Structure (Current State)

```
src/main/java/com/founder/debateapp/
├── DebateAppApplication.java              # @EnableJpaAuditing @EnableMongoAuditing @EnableAsync @EnableScheduling
├── config/
│   └── BeanConfig.java                    # DaoAuthenticationProvider, BCryptPasswordEncoder, ObjectMapper
│
├── controller/
│   ├── auth/AuthenticationController.java # register, authenticate, activate-account, resend-activation
│   ├── user/UserController.java           # /user/me + /user/me/profile + email/password change
│   └── debate/DebateController.java       # POST/GET/PUT/DELETE /debate (yalnızca CREATE + READ çalışır)
│
├── dto/
│   ├── request/
│   │   ├── auth/                          # AuthenticationRequest, RegistrationRequest
│   │   ├── user/                          # UserUpdateRequest, UserPatchRequest, UserProfileUpdateRequest, UserProfilePatchRequest
│   │   │                                  # EmailChangeRequest, EmailChangeConfirmRequest, PasswordChangeRequest, PasswordChangeConfirmRequest
│   │   └── debate/                        # DebateCreateRequest, DebateUpdateRequest
│   └── response/
│       ├── auth/AuthenticationResponse    # token field
│       ├── user/                          # UserResponse, UserProfileResponse
│       └── debate/DebateResponse
│
├── entity/
│   ├── BaseEntity.java                    # createdAt, updatedAt, deleted (@MappedSuperclass)
│   ├── role/Role.java                     # id, name, users (ManyToMany)
│   ├── user/
│   │   ├── User.java                      # implements UserDetails, OneToOne UserProfile
│   │   ├── UserProfile.java              # bio, education, profilePictureUrl, location
│   │   ├── Token.java                     # Activation code
│   │   ├── TokenType.java                 # ACTIVATE_ACCOUNT, EMAIL_CHANGE, PASSWORD_CHANGE
│   │   └── TokenStatus.java               # PENDING, USED, EXPIRED, REVOKED
│   ├── debate/
│   │   ├── Debate.java                    # Core entity, extends BaseEntity
│   │   ├── DebateParticipant.java         # debate, user, side, role, status
│   │   ├── Vote.java                      # debate, voter, side
│   │   ├── DebateOutcome.java             # debate, winningSide, resultType, voteCounts
│   │   ├── Tag.java                       # name, slug, usageCount
│   │   ├── DebateStatus.java              # DRAFT, SCHEDULED, LIVE, COMPLETED, CANCELLED
│   │   ├── DebateFormat.java              # ONE_VS_ONE, TEAM, FREE_FOR_ALL, PANEL
│   │   ├── DebateVisibility.java          # PUBLIC, PRIVATE, INVITE_ONLY
│   │   ├── ParticipantSide.java           # FOR, AGAINST, MODERATOR, OBSERVER
│   │   ├── ParticipantRole.java           # CREATOR, PARTICIPANT, MODERATOR
│   │   ├── ParticipantStatus.java         # INVITED, ACCEPTED, DECLINED, KICKED, LEFT
│   │   └── ResultType.java               # WINNER, DRAW, CANCELLED, NO_CONTEST
│   └── outbox/
│       ├── OutboxEvent.java               # aggregateType, aggregateId, eventType, payload (JSONB)
│       ├── AggregateType.java             # USER, PROFILE, DEBATE, PARTICIPANT, VOTE, RESULT, ARGUMENT, REACTION, CHAT
│       └── EventType.java                 # 23 event types
│
├── document/
│   ├── user/UserProfileDocument.java      # userId, name, bio, education, etc.
│   └── debate/
│       ├── DebateSessionDocument.java     # debateId, topic, tags, creator, status, format...
│       ├── DebateParticipantDocument.java # session embed, participants[], events[]
│       ├── DebateActionDocument.java      # session embed, arguments[], reactions[]
│       ├── DebateChatDocument.java        # session embed, messages[]
│       └── embed/                         # SessionEmbed, UserEmbed, ParticipantItem, EventItem, ArgumentItem, ReactionItem, MessageItem
│
├── mapper/
│   ├── UserMapper.java                    # User + UserProfile mapping methods
│   └── DebateMapper.java                  # Debate mapping methods
│
├── repository/
│   ├── role/RoleRepository.java
│   ├── user/
│   │   ├── UserRepository.java
│   │   ├── TokenRepository.java
│   │   └── UserProfileRepository.java
│   ├── debate/
│   │   ├── DebateRepository.java
│   │   ├── TagRepository.java
│   │   ├── DebateParticipantRepository.java      # MINIMAL — custom query yok
│   │   ├── VoteRepository.java                   # MINIMAL — custom query yok
│   │   └── DebateOutcomeRepository.java           # MINIMAL — custom query yok
│   ├── outbox/OutboxEventRepository.java
│   ├── MongoUserProfileRepository.java            # YANLIŞ YER — repository/mongo/ olmalı, MongoTemplate olmalı
│   ├── MongoDebateSessionRepository.java          # YANLIŞ YER — repository/mongo/ olmalı, MongoTemplate olmalı
│   ├── MongoDebateParticipantRepository.java      # YANLIŞ YER — repository/mongo/ olmalı, MongoTemplate olmalı
│   ├── MongoDebateActionRepository.java           # YANLIŞ YER — repository/mongo/ olmalı, MongoTemplate olmalı
│   └── MongoDebateChatRepository.java             # YANLIŞ YER — repository/mongo/ olmalı, MongoTemplate olmalı
│
├── security/
│   ├── SecurityConfig.java
│   ├── JwtFilter.java
│   ├── JwtService.java
│   └── UserDetailsServiceImpl.java
│
├── service/
│   ├── core/
│   │   ├── auth/AuthenticationService.java       # BUGS: no outbox events, no UserProfile creation, no enabled check
│   │   ├── email/EmailService.java
│   │   ├── user/UserService.java                 # BUGS: no outbox events published
│   │   └── debate/DebateService.java             # BUGS: no ownership check, reads from PG (should read MongoDB)
│   ├── document/                                  # ÇOK EKSİK — sadece basic findByX + save
│   │   ├── UserProfileDocumentService.java
│   │   ├── DebateSessionDocumentService.java
│   │   ├── DebateParticipantDocumentService.java
│   │   ├── DebateActionDocumentService.java
│   │   └── DebateChatDocumentService.java
│   └── sync/
│       ├── event/                                 # 14 event record DTOs
│       ├── listener/OutboxSyncListener.java       # MongoDB sync (USER + PROFILE events only — DEBATE/PARTICIPANT/VOTE eksik)
│       └── outbox/
│           ├── OutboxHelper.java                  # Shared saveOutbox() utility — tüm servisler bunu kullanır
│           └── OutboxProcessor.java               # Scheduled poller fallback
│
├── exception/
│   ├── handler/GlobalExceptionHandler.java   # @RestControllerAdvice, tam implemente
│   ├── handler/ExceptionResponse.java        # Hata response wrapper
│   ├── handler/BusinessErrorCodes.java       # Enum error kodları
│   └── error/                                # 7 custom exception sınıfı
└── util/                                  # EMPTY — not yet implemented
```

---

## Architecture Rules

### Layered Architecture
```
Write (PG-First):
  Controller → Service → PG Repository
                    ↓
                 Mapper (DTO ↔ Entity)
                    ↓
             OutboxHelper.saveOutbox() → OutboxEvent
                    ↓
             OutboxSyncListener → MongoDB Document Service

Write (Mongo-First):
  Controller → Service → MongoDB Document Service → MongoDB

Read:
  Controller → Service → MongoDB Document Service → MongoDB
```

- Controller **never** accesses repository directly
- Controller **never** exposes entities (always use DTOs)
- Service layer contains business logic, uses mapper
- PG-First Service writes to PostgreSQL + outbox event via `OutboxHelper` → listeners sync to MongoDB
- Mongo-First Service writes directly to MongoDB
- **Tüm read işlemleri MongoDB'den yapılır** — PostgreSQL read endpoint olarak kullanılmaz
- `OutboxHelper` (`service/sync/outbox/OutboxHelper.java`) tüm servisler için shared utility — her servis kendi `saveOutbox` yazmaz

### Outbox Pattern
- `OutboxHelper.saveOutbox()` her PG-First serviste, PG write ile aynı transaction içinde çağrılır
- `@TransactionalEventListener(phase = AFTER_COMMIT)` ile asenkron MongoDB'e sync
- `OutboxProcessor` scheduled fallback — kaçıran event'leri her 30s'de tekrar işler
- MongoDB sync: `OutboxSyncListener` event type'a göre ilgili Document Service'i çağırır

### Multi-Listener Event Architecture (Gelecek)

Her outbox event birden fazla listener tarafından işlenebilir:
1. **OutboxSyncListener** → MongoDB projection sync (mevcut)
2. **(Phase 4) RedisSyncListener** → Redis state update
3. **(Phase 5) WebSocketListener** → gerçek zamanlı client push

### DTO Pattern
- Request DTOs: Java `record`, with Jakarta Validation
- Response DTOs: Java `record`
- Entity ↔ DTO conversion: **MapStruct**
- Never return entity directly as response

### Mapping Rules
- `@Mapper(unmappedTargetPolicy = ReportingPolicy.IGNORE)` — BaseEntity fields auto-ignored
- `nullValuePropertyMappingStrategy = IGNORE` — null fields skipped for PATCH
- Password **never** passes through mapper — always encoded in service
- Email change is a **separate flow** — ignored in mapper

### Auth Pattern
- `@AuthenticationPrincipal User currentUser` — user from JWT
- `/me` endpoints — no user ID in path, resolved from token
- Public: `/auth/**`, Swagger paths — everything else requires authentication

### Entity Rules
- `BaseEntity` → `createdAt` (Instant), `updatedAt` (Instant), `deleted` (boolean)
- ID: `Integer` + `GenerationType.IDENTITY` (not UUID)
- Soft delete: `deleted = true`, no hard delete
- `@Builder.Default` to initialize collection fields (`new ArrayList<>()`)
- Timestamps: `Instant` (except Token entity — uses `LocalDateTime`)

### MongoDB Repository Rules
- **MongoTemplate kullanılır** — `MongoRepository` extend edilmez
- Konum: `repository/mongo/` package altında
- Complex query, aggregation, dynamic filtering desteği için MongoTemplate
- Document Service'ler MongoTemplate repository'lerini kullanır

### Exception Handling (Implemented)
- `@RestControllerAdvice` → `GlobalExceptionHandler.java`
- `ExceptionResponse` wrapper DTO → `BusinessErrorCodes` enum ile hata kodları
- 7 custom exception: `UserNotFoundException`, `UserAlreadyExistsException`, `PasswordMismatchException`, `OperationNotPermittedException`, `IncorrectPasswordException`, `ActivationTokenException`, `AccountAlreadyActivatedException`
- Service'ler hala bazı yerlerde `IllegalStateException` fırlatıyor → custom exception'a çevrilmeli

---

## Read Strategy (ÖNEMLİ)

**Temel Kural:** Tüm GET endpoint'leri MongoDB document'leri üzerinden yanıt verir. PostgreSQL sadece write source of truth olarak kullanılır.

| Entity | Write (PG) | Read (MongoDB) | Document |
|--------|-----------|---------------|----------|
| User | ✅ PG User entity | MongoDB | UserProfileDocument |
| UserProfile | ✅ PG UserProfile entity | MongoDB | UserProfileDocument |
| Debate | ✅ PG Debate entity | MongoDB | DebateSessionDocument |
| Participant | ✅ PG DebateParticipant entity | MongoDB | DebateParticipantDocument |
| Vote | ✅ PG Vote entity | MongoDB | DebateParticipantDocument (vote counts) |
| DebateOutcome | ✅ PG DebateOutcome entity | MongoDB | DebateSessionDocument (result) |
| Argument | ❌ PG tablo yok | MongoDB | DebateActionDocument |
| Reaction | ❌ PG tablo yok | MongoDB | DebateActionDocument |
| Chat | ❌ PG tablo yok | MongoDB | DebateChatDocument |

### Read API Gereksinimleri

Kullanıcılar şunları yapabilmeli:
- **Session listeleme** — uygun debate'leri filtreleyerek listele (status, visibility, tags, search, pagination)
- **Session detay** — tek bir debate'nin tüm detayını görme (katılımcılar, argümanlar, oylar)
- **Visibility bazlı filtreleme:**
  - `PUBLIC` → herkes görebilir
  - `INVITE_ONLY` → sadece davet edilenler görebilir
  - `PRIVATE` → sadece katılımcılar görebilir
- **Session'a katılım** — uygun debate'ye katılma isteği

---

## API Endpoints

### Mevcut Endpoints

Base path: `/api/v1` (context-path)

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| POST | `/auth/register` | Public | Register, activation email sent |
| POST | `/auth/authenticate` | Public | Login, returns JWT |
| GET | `/auth/activate-account?code=` | Public | Activate account (6-digit code) |
| POST | `/auth/resend-activation` | Public | Resend activation code |
| GET | `/user/me` | JWT | View profile (PG) |
| PUT | `/user/me` | JWT | Full profile update (PG) |
| PATCH | `/user/me` | JWT | Partial profile update (PG) |
| DELETE | `/user/me` | JWT | Soft-delete account (PG) |
| POST | `/user/me/change-email` | JWT | Request email change |
| POST | `/user/me/confirm-email` | JWT | Confirm email change |
| POST | `/user/me/change-password` | JWT | Request password change |
| POST | `/user/me/confirm-password` | JWT | Confirm password change |
| GET | `/user/me/profile` | JWT | View extended profile (PG) |
| PUT | `/user/me/profile` | JWT | Full extended profile update (PG) |
| PATCH | `/user/me/profile` | JWT | Partial extended profile update (PG) |
| POST | `/debate` | JWT | Create debate (PG + outbox) |
| GET | `/debate/{id}` | JWT | Get debate by ID (PG — MongoDB'ye taşınacak) |
| PUT | `/debate/{id}` | JWT | Update debate (PG + outbox — ownership check eksik) |
| DELETE | `/debate/{id}` | JWT | Soft-delete debate (PG — ownership check eksik) |

### Planlanan Endpoints (Phase 3.5)

| Method | Path | Auth | Description | Kaynak |
|--------|------|------|-------------|--------|
| GET | `/debates` | JWT | Debate listesi (filtreli: status, visibility, tags, search, page) | MongoDB |
| GET | `/debates/{id}` | JWT | Debate detay (MongoDB'den taşınacak) | MongoDB |
| GET | `/debates/{id}/participants` | JWT | Katılımcı listesi | MongoDB |
| GET | `/debates/{id}/arguments` | JWT | Argüman listesi | MongoDB |
| GET | `/debates/{id}/chat` | JWT | Chat mesajları | MongoDB |
| GET | `/debates/{id}/votes` | JWT | Oy sayıları | MongoDB |
| POST | `/debates/{id}/join` | JWT | Debate'ye katıl | PG + outbox |
| POST | `/debates/{id}/invite` | JWT | Katılımcı davet et (creator only) | PG + outbox |
| POST | `/debates/{id}/accept` | JWT | Daveti kabul et | PG + outbox |
| POST | `/debates/{id}/decline` | JWT | Daveti reddet | PG + outbox |
| POST | `/debates/{id}/leave` | JWT | Debate'den ayrıl | PG + outbox |
| DELETE | `/debates/{id}/kick/{userId}` | JWT | Katılımcı at (creator only) | PG + outbox |
| POST | `/debates/{id}/start` | JWT | Debate'yi başlat (creator only) | PG + outbox |
| POST | `/debates/{id}/end` | JWT | Debate'yi bitir (creator only) | PG + outbox |
| POST | `/debates/{id}/cancel` | JWT | Debate'yi iptal et (creator only) | PG + outbox |
| POST | `/debates/{id}/vote` | JWT | Oy kullan | PG + outbox |
| POST | `/debates/{id}/argument` | JWT | Argüman ekle | MongoDB |
| PUT | `/debates/{id}/argument/{argId}` | JWT | Argüman güncelle | MongoDB |
| POST | `/debates/{id}/argument/{argId}/react` | JWT | Reaksiyon ekle | MongoDB |
| POST | `/debates/{id}/chat` | JWT | Chat mesaj gönder | MongoDB |
| PUT | `/debates/{id}/chat/{msgId}` | JWT | Chat mesaj düzenle | MongoDB |
| DELETE | `/debates/{id}/chat/{msgId}` | JWT | Chat mesaj sil | MongoDB |

---

## Configuration

| File | Port | DB | Profile |
|------|------|----|----|
| application.yml | 8088 | — | dev (active) |
| application-dev.yml | — | localhost:5432/debate_app, ddl-auto: validate | flyway: enabled: true |
| application-prod.yml | — | env vars | ddl-auto: validate, flyway: enabled |

JWT dev secret: `u+qgOC7/7sHM+Ogi/g7Jl42YHAqB7ZXKhr56E5SE654=` (Base64 format)

---

## Known Bugs & Technical Debt

| # | Issue | File | Priority |
|---|-------|------|----------|
| 1 | ~~JWT secret not Base64~~ | ~~application-dev.yml~~ | FIXED |
| 2 | ~~activate() logic inverted~~ | ~~AuthenticationService.java~~ | FIXED |
| 3 | ~~No global exception handler~~ | ~~exception/~~ | FIXED |
| 4 | ~~No ApiResponse wrapper~~ | ~~—~~ | FIXED |
| 5 | ~~spring-boot-devtools listed twice in pom.xml~~ | ~~pom.xml~~ | FIXED |
| 6 | ~~CommandLineRunner yorum satırında~~ | ~~DebateAppApplication.java~~ | FIXED — aktif |
| 7 | ~~No duplicate email check~~ | ~~AuthenticationService.register()~~ | FIXED — check mevcut |
| 8 | **Disabled user can login** (no enabled check) | AuthenticationService.authenticate() | HIGH |
| 9 | **UserProfile registration'da oluşturulmuyor** | AuthenticationService.register() | CRITICAL |
| 10 | **USER/PROFILE outbox events hiç publish edilmiyor** → MongoDB sync bozuk | AuthenticationService + UserService | CRITICAL |
| 11 | **DebateOutcome.decidedAt NOT NULL** ama @PrePersist yok | DebateOutcome.java | HIGH |
| 12 | **No debate ownership check** — herkes her debate'yi güncelleyebilir/silebilir | DebateService + DebateController | HIGH |
| 13 | **User.builder() roles/tokens null** → NPE riski | User.java | MEDIUM |
| 14 | **Tag.usageCount hiç artmıyor** | DebateService.resolveTags() | MEDIUM |
| 15 | **MongoDB repoları root repository/ klasöründe** — repository/mongo/ olmalı | repository/Mongo*.java | STRUCTURAL |
| 16 | **MongoDB repoları MongoRepository extend ediyor** — MongoTemplate olmalı | repository/Mongo*.java | STRUCTURAL |
| 17 | **DebateService.getById PG'den okuyor** — MongoDB'den okumalı | DebateService.java | HIGH |
| 18 | **DebateController update/delete currentUser geçmiyor** — ownership check imkansız | DebateController.java | HIGH |
| 19 | **deletePermanently() aynı soft-delete'i yapıyor** — delete() ile aynı | UserService.java | LOW |
| 20 | CORS disabled | SecurityConfig.java | LOW |
| 21 | BCrypt strength 10 | BeanConfig.java | LOW |
| 22 | Email template says 15 min, code sets 10 min | activate_account.html | LOW |
| 23 | **OutboxSyncListener sadece USER/PROFILE events işliyor** — DEBATE/PARTICIPANT/VOTE handler yok | OutboxSyncListener.java | HIGH |
| 24 | **MongoDB Document Services çok eksik** — sadece basic findByX + save, listeleme/filtreleme yok | service/document/*.java | HIGH |

---

## Roadmap (Current Status)

### Phase 0 — Infrastructure ✅
- [x] Spring Boot project scaffold
- [x] Dockerfile (multi-stage build)
- [x] docker-compose.yml (PostgreSQL + MongoDB + MailDev)
- [x] application.yml with profiles
- [x] Flyway dependency in pom.xml
- [x] MongoDB container in docker-compose.yml
- [x] spring-boot-starter-data-mongodb dependency in pom.xml
- [x] Global exception handler + ApiResponse wrapper
- [x] Flyway migrations (V1-V16, 16 migration)
- [x] MongoDB config (via Spring Boot auto-config)
- [ ] MongoDB config class (explicit)
- [ ] CORS config (currently disabled)
- [ ] .env.example

### Phase 1 — Authentication (PARTIALLY COMPLETE)
- [x] User entity + UserRepository
- [x] JwtService (generate + validate)
- [x] JwtFilter (OncePerRequestFilter)
- [x] UserDetailsServiceImpl
- [x] SecurityConfig
- [x] AuthenticationController (register, authenticate, activate-account, resend-activation)
- [x] AuthenticationService
- [x] Auth DTOs
- [x] Email activation flow (6-digit code)
- [x] Email change flow (request + confirm)
- [x] Password change flow (request + confirm)
- [ ] RefreshToken entity + repository
- [ ] Refresh token mechanism
- [ ] Logout endpoint
- [ ] Auth tests

### Phase 2 — User Profile (PARTIALLY COMPLETE)
- [x] UserController (GET/PUT/PATCH/DELETE /me + email/password change)
- [x] UserService (profile CRUD + soft delete)
- [x] UserMapper (MapStruct — create, update, patch, response)
- [x] User DTOs (all request + response DTOs)
- [x] UserProfile entity + repository + mapper methods
- [x] UserProfile endpoints (GET/PUT/PATCH /me/profile)
- [x] User outbox events (USER_CREATED/UPDATED/DELETED, PROFILE_CREATED/UPDATED)
- [x] MongoDB UserProfile sync via OutboxSyncListener
- [ ] **BUG: AuthenticationService.register() outbox event publish ETMİYOR** → MongoDB sync çalışmıyor
- [ ] **BUG: UserService update/delete outbox event publish ETMİYOR** → MongoDB sync çalışmıyor
- [ ] **BUG: UserProfile register sırasında oluşturulmuyor** → /me/profile 404 veriyor
- [ ] **BUG: AuthenticationService.authenticate() enabled check yok** → disabled user login olabilir
- [ ] **BUG: UserService.update/delete → USER_UPDATED/DELETED outbox event publish etmiyor**
- [ ] **BUG: UserService.updateProfile/patchProfile → PROFILE_UPDATED outbox event publish etmiyor**
- [ ] Password reset via email (forgot password)
- [ ] User tests

### Phase 3 — Debate Core (TEMPLATE COMPLETE)
- [x] Debate schema design (PostgreSQL) — `docs/debate-core-schema.md`
- [x] Debate + Participant + Vote + Outcome + Tag entities (PostgreSQL)
- [x] All ENUM types (DebateStatus, DebateFormat, DebateVisibility, ParticipantSide/Role/Status, ResultType)
- [x] Outbox entities (OutboxEvent, AggregateType, EventType)
- [x] MongoDB document classes (5 collections + 7 embed classes)
- [x] MongoDB document services (5 services — basic shells)
- [x] Debate CRUD endpoints (create + read only — update/delete eksik)
- [x] OutboxSyncListener (USER + PROFILE events only)
- [x] OutboxProcessor (scheduled fallback — 14 event types)
- [x] Event DTOs (14 event records)
- [x] OutboxHelper shared utility
- [x] Flyway migration (V7-V16 — ENUM types, tables, seed data)
- [x] ddl-auto: validate, flyway: enabled: true

### Phase 3.5 — Core Completion + Business Logic (CURRENT)

#### 3.5.1 MongoDB Repository Dönüşümü
- [ ] MongoDB repoları → `repository/mongo/` package'ine taşı
- [ ] `MongoRepository` → `MongoTemplate` dönüşümü (complex query, aggregation, dynamic filtering)
- [ ] MongoDB Document Services güncelle — MongoTemplate repolarını kullanacak şekilde
- [ ] Gerekli MongoDB index'leri oluştur

#### 3.5.2 Event Genişletme
- [ ] Eksik event DTO'ları: ResultDecidedEvent
- [ ] `OutboxSyncListener` genişletmesi:
  - DEBATE_CREATED/UPDATED → DebateSessionDocument sync
  - DEBATE_STARTED/COMPLETED/CANCELLED → DebateSessionDocument status güncelleme
  - PARTICIPANT_INVITED/ACCEPTED/LEFT → DebateParticipantDocument sync
  - VOTE_CAST → DebateParticipantDocument vote count güncelleme
  - RESULT_DECIDED → DebateSessionDocument result sync
- [ ] `OutboxProcessor` genişletmesi → yeni EventType deserialization'ları

#### 3.5.3 Read API (MongoDB)
- [ ] `GET /debates` — Session listeleme (status, visibility, tags, search, pagination)
- [ ] `GET /debates/{id}` — Session detay (MongoDB'den, PG'den değil)
- [ ] Visibility bazlı filtreleme:
  - PUBLIC → herkes
  - INVITE_ONLY → sadece davet edilen kullanıcılar
  - PRIVATE → sadece katılımcılar
- [ ] `GET /debates/{id}/participants` — Katılımcı listesi
- [ ] `GET /debates/{id}/arguments` — Argüman listesi
- [ ] `GET /debates/{id}/chat` — Chat mesajları
- [ ] `GET /debates/{id}/votes` — Oy sayıları
- [ ] Response DTO'lar: DebateListResponse, DebateDetailResponse, ParticipantListResponse, ArgumentListResponse, ChatMessageListResponse, VoteCountResponse

#### 3.5.4 Participant System (PG-First)
- [ ] `service/core/participant/ParticipantService.java` — join, invite, accept, decline, kick, leave
- [ ] PG DebateParticipant yazma + OutboxEvent (OutboxHelper kullanarak)
- [ ] DTOs: ParticipantJoinRequest, ParticipantInviteRequest, ParticipantResponse
- [ ] Controller: POST /debates/{id}/join, POST /debates/{id}/invite, POST /debates/{id}/accept, POST /debates/{id}/decline, POST /debates/{id}/leave, DELETE /debates/{id}/kick/{userId}
- [ ] Visibility bazlı erişim kontrolü (PUBLIC=doğrudan katılım, INVITE_ONLY=davet gerekli, PRIVATE=davet gerekli)

#### 3.5.5 Debate Session Lifecycle (PG-First)
- [ ] `service/core/session/DebateSessionService.java` — start, end, cancel
- [ ] Status transitions: DRAFT → SCHEDULED → LIVE → COMPLETED / CANCELLED
- [ ] PG status güncelleme + OutboxEvent (OutboxHelper kullanarak)
- [ ] Controller: POST /debates/{id}/start, POST /debates/{id}/end, POST /debates/{id}/cancel
- [ ] DebateOutcome creation (end sırasında)

#### 3.5.6 Vote System (PG-First)
- [ ] `service/core/vote/VoteService.java` — castVote
- [ ] PG Vote yazma + OutboxEvent (OutboxHelper kullanarak)
- [ ] DTOs: VoteRequest, VoteCountResponse
- [ ] Controller: POST /debates/{id}/vote, GET /debates/{id}/votes

#### 3.5.7 Argument System (Mongo-First)
- [ ] `service/core/argument/ArgumentService.java` — add, update
- [ ] Direkt MongoDB DebateActionDocument write
- [ ] DTOs: ArgumentCreateRequest, ArgumentUpdateRequest, ArgumentResponse
- [ ] Controller: POST /debates/{id}/argument, PUT /debates/{id}/argument/{argId}

#### 3.5.8 Reaction System (Mongo-First)
- [ ] `service/core/reaction/ReactionService.java` — add
- [ ] Direkt MongoDB DebateActionDocument write
- [ ] DTOs: ReactionRequest, ReactionResponse
- [ ] Controller: POST /debates/{id}/argument/{argId}/react

#### 3.5.9 Chat System (Mongo-First)
- [ ] `service/core/chat/ChatService.java` — send, edit, delete
- [ ] Direkt MongoDB DebateChatDocument write
- [ ] DTOs: ChatMessageRequest, ChatMessageEditRequest, ChatMessageResponse
- [ ] Controller: POST /debates/{id}/chat, PUT /debates/{id}/chat/{msgId}, DELETE /debates/{id}/chat/{msgId}

#### 3.5.10 Security & Permissions
- [ ] Update SecurityConfig for all new endpoints
- [ ] Service-level permission checks (creator-only, participant-only, observer)
- [ ] Visibility-based access control

### Phase 4 — Redis & Real-Time (DEFERRED)
Redis cache, live state, presence, heartbeat, rate limiting.
Real-time WebSocket/SSE transport layer.
Backend event infrastructure already supports it.
- [ ] Redis config + RedisTemplate beans
- [ ] Redis cache services (presence, debate state, chat buffer, vote counters)
- [ ] RedisSyncListener — Hem OutboxEvent hem ApplicationEvent dinler
- [ ] WebSocket / SSE infrastructure
- [ ] Live debate session management
- [ ] Real-time vote streaming
- [ ] Rate limiting via Redis

### Phase 5 — Spaces & Communities (NOT STARTED)
- [ ] Space entity (X-like spaces for live audio/video debate rooms)
- [ ] Community entity (topic-based groups)
- [ ] Membership and role management
- [ ] Space chat history (MongoDB)

### Phase 6 — Social Features (NOT STARTED)
- [ ] Post entity (X-like posts/replies)
- [ ] Friendship / Follow system
- [ ] Notification system
- [ ] Badge and leaderboard system (MongoDB)

### Phase 7 — Media & AWS S3 (NOT STARTED)
### Phase 8 — Notifications & Polish (NOT STARTED)

---

## Agent Communication Rules

1. **Language:** Respond in Turkish
2. **Brevity:** No unnecessary explanation, produce solutions directly
3. **Verification:** Run `./mvnw.cmd clean package -DskipTests` after every change
4. **Convention compliance:** Follow existing code style — record DTO, Lombok, constructor injection
5. **No surprises:** Do not add new dependencies or make major architectural changes without asking
6. **Roadmap awareness:** Check the table above before adding features — is it already done?
7. **Bug awareness:** Take the known bugs list into account
8. **Multi-listener:** Her event birden fazla listener tarafından dinlenebilir. Yeni listener eklerken mevcut MongoDB listener'ı bozma
9. **OutboxHelper:** Tüm PG-First servisler outbox event yayınlamak için `OutboxHelper.saveOutbox()` kullanır — kendi saveOutbox metodunu yazma
10. **Read = MongoDB:** Tüm GET endpoint'leri MongoDB document'leri üzerinden yanıt verir, PostgreSQL değil
11. **MongoTemplate:** MongoDB repoları `MongoTemplate` kullanır, `MongoRepository` extend etmez
