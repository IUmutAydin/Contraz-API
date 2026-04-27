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
| **Transactional / Source of Truth** | PostgreSQL 17 | Normalized relational data: users, debates, participants, winners, friendships, outbox events |
| **Read Replica / Document Store** | MongoDB 8 | Read-optimized projections, badge/leaderboard data, debate session history, space/community chat |
| **Cache** | Redis 7 | Session cache, rate limiting (not yet active) |
| **Sync Mechanism** | Transactional Outbox + Scheduled Poller | PostgreSQL outbox tables → MongoDB projections |

**Sync Strategy:** Every write goes to PostgreSQL first. An outbox table captures the event.
A scheduled/transactional outbox processor reads pending events and writes projections to MongoDB.
MongoDB is NOT a passive backup — it stores domain-specific documents (badges, leaderboards, chat history)
that are queried independently.

## Tech Stack

| Technology | Version | Usage |
|-----------|----------|----------|
| Spring Boot | 4.0.5 | Framework |
| Java | 21 | Language |
| Maven | — | Build |
| PostgreSQL | 17 | Primary DB (transactional) |
| MongoDB | 8 | Secondary DB (read-optimized, documents) |
| Flyway | managed | DB Migration (dev + prod) — PostgreSQL only |
| Redis | 7 | Cache (not yet active) |
| Spring Security | 6+ | JWT auth |
| JJWT | 0.12.6 | Token generate/validate |
| MapStruct | 1.6.3 | DTO ↔ Entity mapping |
| Lombok | managed | Boilerplate |
| Jakarta Validation | managed | Request validation |
| Thymeleaf | managed | Email templates |
| SpringDoc OpenAPI | 3.0.2 | Swagger UI |

## Development Commands

```bash
./mvnw clean package -DskipTests          # Build
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev  # Dev server (port 8088)
./mvnw test                                # Test
docker compose up -d                        # PostgreSQL + Redis + MongoDB + MailDev
```

## Project Structure (Current State)

```
src/main/java/com/founder/debateapp/
├── DebateAppApplication.java              # @EnableJpaAuditing, "USER" role seed
├── config/
│   └── BeanConfig.java                    # DaoAuthenticationProvider, BCryptPasswordEncoder
├── controller/
│   ├── auth/AuthenticationController.java # register, authenticate, activate-account
│   └── user/UserController.java           # GET/PUT/PATCH/DELETE /user/me
├── dto/
│   ├── request/
│   │   ├── auth/                          # AuthenticationRequest, RegistrationRequest
│   │   └── user/                          # UserUpdateRequest, UserPatchRequest, PasswordChangeRequest (UNUSED)
│   └── response/
│       ├── auth/AuthenticationResponse    # Only token field
│       └── user/UserResponse              # id, firstName, lastName, email, birthDate, enabled, createdAt
├── entity/
│   ├── BaseEntity.java                    # createdAt, updatedAt, deleted (@MappedSuperclass)
│   ├── role/Role.java                     # id, name, users (ManyToMany)
│   └── user/
│       ├── User.java                      # implements UserDetails, Integer id, tokens (OneToMany)
│       └── Token.java                     # Activation code (NOT refresh token), LocalDateTime
├── mapper/
│   └── UserMapper.java                    # MapStruct: toUser, toResponse, updateFromRequest, patchFromRequest
├── repository/
│   ├── role/RoleRepository.java           # findByName
│   └── user/
│       ├── UserRepository.java            # findByEmail
│       └── TokenRepository.java           # findByToken
├── security/
│   ├── SecurityConfig.java                # Stateless JWT, /auth/** permitAll, CORS disabled
│   ├── JwtFilter.java                     # OncePerRequestFilter, Bearer token extract
│   ├── JwtService.java                    # JJWT 0.12.6 (parseSignedClaims, verifyWith)
│   └── UserDetailsServiceImpl.java        # loadUserByUsername (email)
├── service/
│   ├── auth/AuthenticationService.java    # register, authenticate, activate
│   ├── email/EmailService.java            # Thymeleaf + JavaMailSender
│   └── user/UserService.java              # getProfile, updateProfile, patchProfile, delete (soft)
├── exception/                             # EMPTY — not yet implemented
└── util/                                  # EMPTY — not yet implemented
```

## Architecture Rules

### Layered Architecture
```
Controller → Service → Repository
                ↓
             Mapper (DTO ↔ Entity)
```
- Controller **never** accesses repository directly
- Controller **never** exposes entities (always use DTOs)
- Service layer contains business logic, uses mapper

### DTO Pattern
- Request DTOs: Java `record`, with Jakarta Validation
- Response DTOs: Java `record`
- Entity ↔ DTO conversion: **MapStruct** (`UserMapper`)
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

### Exception Handling (Not Yet Implemented)
- Custom exceptions extend `RuntimeException`
- Global handler via `@RestControllerAdvice`
- `ApiResponse<T>` wrapper DTO (not yet created)
- Services throw `IllegalStateException` — to be converted to custom exceptions

### PostgreSQL ↔ MongoDB Sync Pattern (To Be Implemented)
- Every write operation goes to PostgreSQL first
- Outbox tables capture change events within the same transaction
- A scheduled processor polls outbox tables and writes projections to MongoDB
- Outbox table structure: `id`, `aggregate_type`, `aggregate_id`, `event_type`, `payload` (JSONB), `created_at`, `processed` (boolean)
- MongoDB stores: read-optimized user profiles, badges, leaderboards, debate session transcripts, space/community chat history
- MongoDB collections are NOT mirrors — they are independently shaped for their query patterns

## API Endpoints (Current)

Base path: `/api/v1` (context-path)

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| POST | `/auth/register` | Public | Register, activation email sent |
| POST | `/auth/authenticate` | Public | Login, returns JWT |
| GET | `/auth/activate-account?token=` | Public | Activate account (6-digit code) |
| GET | `/user/me` | JWT | View profile |
| PUT | `/user/me` | JWT | Full profile update |
| PATCH | `/user/me` | JWT | Partial profile update |
| DELETE | `/user/me` | JWT | Soft-delete account |

## Configuration

| File | Port | DB | Profile |
|------|------|----|----|
| application.yml | 8088 | — | dev (active) |
| application-dev.yml | — | localhost:5432/debate_app, ddl-auto: create-drop | flyway: enabled |
| application-prod.yml | — | env vars | ddl-auto: validate, flyway: enabled |

JWT dev secret: `u+qgOC7/7sHM+Ogi/g7Jl42YHAqB7ZXKhr56E5SE654=` (Base64 format — FIXED)

## Known Bugs & Technical Debt

| # | Issue | File | Priority |
|---|-------|------|----------|
| 1 | ~~JWT secret not Base64~~ | ~~application-dev.yml~~ | FIXED |
| 2 | Disabled user can login (no enabled check) | AuthenticationService.authenticate() | HIGH |
| 3 | activate() logic inverted: `isAfter` should be `isBefore` | AuthenticationService.java:116 | HIGH |
| 4 | No duplicate email check (relies on DB constraint) | AuthenticationService.register() | MEDIUM |
| 5 | No global exception handler | exception/ (empty) | MEDIUM |
| 6 | No ApiResponse wrapper | — | MEDIUM |
| 7 | CORS disabled | SecurityConfig.java | LOW |
| 8 | No Redis config class | config/ | LOW |
| 9 | BCrypt strength 10 (roadmap says 12) | BeanConfig.java | LOW |
| 10 | Email template says 15 min, code sets 10 min | activate_account.html | LOW |
| 11 | PasswordChangeRequest DTO exists but unused | dto/request/user/ | CLEANUP |
| 12 | ~~spring-boot-devtools listed twice in pom.xml~~ | ~~pom.xml~~ | FIXED |

## Roadmap (Current Status)

### Phase 0 — Infrastructure
- [x] Spring Boot project scaffold
- [x] Dockerfile (multi-stage build)
- [x] docker-compose.yml (PostgreSQL + Redis + MongoDB + MailDev)
- [x] application.yml with profiles
- [x] Redis dependency in pom.xml
- [x] Flyway dependency in pom.xml (spring-boot-starter-flyway + flyway-database-postgresql)
- [x] MongoDB container in docker-compose.yml
- [ ] spring-boot-starter-data-mongodb dependency in pom.xml
- [ ] MongoDB config class
- [ ] Redis config class
- [ ] CORS config (currently disabled)
- [ ] Global exception handler + ApiResponse wrapper
- [ ] .env.example

### Phase 1 — Authentication (PARTIALLY COMPLETE)
- [x] User entity + UserRepository
- [x] JwtService (generate + validate)
- [x] JwtFilter (OncePerRequestFilter)
- [x] UserDetailsServiceImpl
- [x] SecurityConfig
- [x] AuthenticationController (register, authenticate, activate-account)
- [x] AuthenticationService
- [x] Auth DTOs
- [x] Email activation flow
- [ ] RefreshToken entity + repository
- [ ] Refresh token mechanism
- [ ] Logout endpoint
- [ ] Rate limiting
- [ ] Auth tests

### Phase 2 — User Profile (PARTIALLY COMPLETE)
- [x] UserController (GET/PUT/PATCH/DELETE /me)
- [x] UserService (profile CRUD + soft delete)
- [x] UserMapper (MapStruct — create, update, patch, response)
- [x] User DTOs (UserUpdateRequest, UserPatchRequest, UserResponse)
- [ ] Password change endpoint + service
- [ ] Email change flow
- [ ] Password reset via email
- [ ] User tests
- [ ] User outbox table + MongoDB sync

### Phase 3 — Debate Core (NOT STARTED)
- [ ] Debate schema design (PostgreSQL)
- [ ] Debate entity, Topic entity, DebateParticipant entity
- [ ] Vote entity, Tag entities
- [ ] Outbox tables for debate events
- [ ] Debate CRUD endpoints
- [ ] Debate service layer
- [ ] Debate DTOs + Mapper

### Phase 4 — Real-Time Debate (NOT STARTED)
- [ ] WebSocket / SSE infrastructure
- [ ] Live debate session management
- [ ] Real-time vote streaming
- [ ] Timer and turn management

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

## Agent Communication Rules

1. **Language:** Respond in Turkish
2. **Brevity:** No unnecessary explanation, produce solutions directly
3. **Verification:** Run `./mvnw clean package -DskipTests` after every change
4. **Convention compliance:** Follow existing code style — record DTO, Lombok, constructor injection
5. **No surprises:** Do not add new dependencies or make major architectural changes without asking
6. **Roadmap awareness:** Check the table above before adding features — is it already done?
7. **Bug awareness:** Take the known bugs list into account
