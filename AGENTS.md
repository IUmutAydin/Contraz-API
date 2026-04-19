# AGENTS.md — Debate App Project Config

## Project Overview

Debate App is a Spring Boot 4.0.5 (Java 21) REST API application for hosting and managing real-time debates. Users register, authenticate via JWT, and participate in structured debate rooms.

## Tech Stack

- **Framework:** Spring Boot 4.0.5, Java 21
- **Build:** Maven
- **Database:** PostgreSQL (users, sessions, debate records)
- **Cache:** Redis (session cache, temporary tokens, rate limiting)
- **Auth:** Spring Security + JJWT (0.12.6) — stateless JWT with refresh tokens
- **API Docs:** SpringDoc OpenAPI 3.0.2 (Swagger UI at `/swagger-ui.html`)
- **Utilities:** Lombok, Jakarta Validation
- **Containerization:** Docker + Docker Compose
- **Future:** AWS S3 (media uploads), WebSocket (real-time debate)

## Project Structure

```
debate-app/
├── AGENTS.md
├── Dockerfile
├── docker-compose.yml
├── .env.example
├── pom.xml
├── src/
│   ├── main/
│   │   ├── java/com/founder/debateapp/
│   │   │   ├── DebateAppApplication.java
│   │   │   ├── config/            # Spring configs (Security, Redis, OpenAPI, CORS)
│   │   │   ├── controller/        # REST controllers
│   │   │   ├── dto/
│   │   │   │   ├── request/       # Inbound request DTOs
│   │   │   │   └── response/      # Outbound response DTOs
│   │   │   ├── entity/            # JPA entities
│   │   │   ├── repository/        # Spring Data JPA repositories
│   │   │   ├── security/          # JWT filter, token provider, UserDetailsService
│   │   │   ├── service/           # Business logic layer
│   │   │   ├── exception/         # Global exception handler + custom exceptions
│   │   │   └── util/              # Constants, helpers
│   │   └── resources/
│   │       ├── application.yml        # Base config
│   │       ├── application-dev.yml    # Dev profile
│   │       └── application-prod.yml   # Prod profile
│   └── test/
│       └── java/com/founder/debateapp/
└── target/
```

## Architecture Decisions

- **Stateless auth:** No server-side sessions. JWT access tokens (short-lived, ~15min) + refresh tokens (stored in PostgreSQL, cached in Redis).
- **Redis usage:** Refresh token cache, rate limiting, temporary session data. NOT used as primary data store.
- **Layered architecture:** Controller → Service → Repository. No direct DB access from controllers.
- **DTO pattern:** Never expose entities directly in API responses. Always map through request/response DTOs.
- **Global error handling:** `@RestControllerAdvice` with consistent `ApiResponse<T>` wrapper.
- **Soft deletes:** Entities use `deleted` boolean flag, never hard-delete user data.

## Development Commands

```bash
# Build
./mvnw clean package -DskipTests

# Run locally (dev profile)
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev

# Run tests
./mvnw test

# Docker
docker compose up -d          # Start PostgreSQL + Redis
docker compose up -d --build  # Rebuild and start all services

# Lint / static analysis (if configured)
./mvnw checkstyle:check
```

## Code Conventions

- Use Lombok annotations (`@Data`, `@Builder`, `@NoArgsConstructor`, `@AllArgsConstructor`) on DTOs and entities.
- Constructor injection (`@RequiredArgsConstructor`) — no `@Autowired` field injection.
- Package-private by default; `public` only for controllers, services, and config classes.
- Entity fields use `Instant` for timestamps (not `Date` or `LocalDateTime`).
- Always validate request DTOs with Jakarta annotations (`@NotBlank`, `@Email`, `@Size`, etc.).
- REST endpoints return `ResponseEntity<ApiResponse<T>>`.
- Exception classes extend `RuntimeException` — no checked exceptions.
- Security: All endpoints default to authenticated. Public endpoints explicitly listed in `SecurityConfig`.

## Database Conventions

- Flyway migrations in `src/main/resources/db/migration/` — naming: `V{version}__{description}.sql`.
- Entity table names: snake_case. Column names: snake_case.
- Every entity has `id` (UUID), `created_at`, `updated_at`, `deleted` columns.
- Use `@EntityListeners(AuditingEntityListener.class)` for auto-populated timestamps.

## API Conventions

- Base path: `/api/v1/`
- Auth endpoints: `/api/v1/auth/**` (public)
- User endpoints: `/api/v1/users/**` (authenticated)
- Debate endpoints: `/api/v1/debates/**` (authenticated)
- Standard HTTP methods: GET (read), POST (create), PUT (full update), PATCH (partial update), DELETE (soft delete).
- Pagination: `page` and `size` query params, return `Page<T>` wrapped in `ApiResponse`.

## Security Notes

- JWT secret must come from environment variable `JWT_SECRET` — never hardcoded.
- Refresh tokens stored hashed in DB.
- Passwords hashed with BCrypt (cost factor 12).
- CORS: configurable via `CORS_ALLOWED_ORIGINS` env var.
- Rate limiting on auth endpoints via Redis.

## Roadmap

### Phase 0 — Infrastructure (CURRENT)
- [x] Spring Boot project scaffold
- [ ] Dockerfile (multi-stage Maven build)
- [ ] docker-compose.yml (PostgreSQL + Redis + App)
- [ ] application.yml with profiles (dev / prod)
- [ ] .env.example with all required variables
- [ ] Add Redis dependency to pom.xml
- [ ] Redis config class
- [ ] OpenAPI / Swagger config
- [ ] CORS config
- [ ] Global exception handler skeleton
- [ ] ApiResponse wrapper DTO

### Phase 1 — Authentication Service
- [ ] User entity + UserRepository
- [ ] RefreshToken entity + RefreshTokenRepository
- [ ] JwtTokenProvider (generate + validate access/refresh tokens)
- [ ] JwtAuthenticationFilter (OncePerRequestFilter)
- [ ] CustomUserDetailsService (load by username/email)
- [ ] SecurityConfig (filter chain, public/private endpoints)
- [ ] AuthController (register, login, logout, refresh-token)
- [ ] AuthService (register, login, logout, refresh token logic)
- [ ] RefreshTokenService (CRUD + Redis cache for refresh tokens)
- [ ] LoginRequest / RegisterRequest / RefreshTokenRequest DTOs
- [ ] AuthResponse DTO (accessToken, refreshToken, expiresIn)
- [ ] Password validation rules
- [ ] Flyway V1 migration: users + refresh_tokens tables
- [ ] Rate limiting on auth endpoints
- [ ] Tests: register, login, logout, token refresh, invalid token

### Phase 2 — User Profile & Account
- [ ] UserProfile entity + repository
- [ ] UserController (GET/PUT /api/v1/users/me)
- [ ] UserService (profile CRUD)
- [ ] Password change endpoint
- [ ] Email verification flow (Spring Mail integration)
- [ ] Password reset via email token
- [ ] Flyway V2 migration: user_profiles table
- [ ] Tests: profile CRUD, password change, email verification

### Phase 3 — Debate Core
- [ ] Debate entity (topic, description, status, created_by, max_participants)
- [ ] DebateParticipant entity (user_id, debate_id, role, side)
- [ ] DebateTopic entity (categories, tags)
- [ ] DebateController (CRUD + join/leave)
- [ ] DebateService (business logic)
- [ ] Debate search & filtering (by topic, status, category)
- [ ] Pagination for debate listings
- [ ] Flyway V3 migration: debates, debate_participants, debate_topics tables
- [ ] Tests: debate CRUD, join/leave, search

### Phase 4 — Real-Time Debate
- [ ] WebSocket config (STOMP over SockJS)
- [ ] Debate message entity + repository
- [ ] Debate turn / timer management
- [ ] Real-time message broadcasting
- [ ] Debate moderation (kick, mute, end debate)
- [ ] Flyway V4 migration: debate_messages table
- [ ] Tests: WebSocket integration, message flow

### Phase 5 — Media & AWS S3
- [ ] Add AWS SDK dependency to pom.xml
- [ ] S3 config class (credentials from env)
- [ ] MediaUploadService (upload, delete, generate presigned URLs)
- [ ] MediaController (upload endpoints)
- [ ] File validation (type, size)
- [ ] Media metadata entity + repository
- [ ] Flyway V5 migration: media table
- [ ] Tests: upload, download, delete, validation

### Phase 6 — Notifications & Polish
- [ ] Notification entity + repository
- [ ] NotificationService (push + in-app)
- [ ] Debate invitation system
- [ ] Analytics / statistics endpoints
- [ ] API rate limiting (global)
- [ ] Production hardening (health checks, metrics, logging)
- [ ] CI/CD pipeline
- [ ] Full integration test suite
