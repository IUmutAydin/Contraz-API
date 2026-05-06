# AGENTS.md — Debate App Microservices

> This file defines the rules AI agents must follow when working with the project.
> Always base decisions on **actual code**, not on this document.
> **Language: Turkish** — agents should respond in Turkish.
> **No comments** in code unless explicitly requested.

---

## Project Overview

Spring Boot 4.0.5 (Java 21) mikroservis mimarisi. Monorepo yapısı.

```
C:\Debate-App\                         ← git root
├── AGENTS.md                          ← this file (global rules)
├── .env                               ← shared environment variables
├── docker-compose.yml                 ← all services + infrastructure
├── .opencode/                         ← agent config + skills
│
├── config-server/                     ← Spring Cloud Config Server (port 8888)
│   └── AGENTS.md                      ← config-specific rules
│
├── eureka-server/                     ← Netflix Eureka (port 8761)
│   └── AGENTS.md                      ← discovery-specific rules
│
├── api-gateway/                       ← Spring Cloud Gateway WebFlux (port 8080)
│   └── AGENTS.md                      ← gateway-specific rules
│
├── user-service/                      ← User/Auth microservice (port 8081)
│   └── AGENTS.md                      ← user-service-specific rules
│
└── debate-service/                    ← Debate microservice (port 8088)
    └── AGENTS.md                      ← debate-service-specific rules
```

---

## Service Responsibilities

| Service | Port | Owns | Database |
|---------|------|------|----------|
| **config-server** | 8888 | Shared configuration (native) | None |
| **eureka-server** | 8761 | Service discovery | None |
| **api-gateway** | 8080 | JWT validation, header enrichment, routing | None |
| **user-service** | 8081 | Auth, user CRUD, profile, email | PostgreSQL (`user_db`) |
| **debate-service** | 8088 | Debate, participant, vote, chat, argument, presence | PostgreSQL (`debate_db`) + MongoDB + Redis |

## Shared Infrastructure

| Layer | Technology | Used By |
|-------|-----------|---------|
| **Transactional** | PostgreSQL 17 | user-service, debate-service (separate instances) |
| **Read Store** | MongoDB 7.0 | debate-service only |
| **Cache + Temp State** | Redis 7 | debate-service only |
| **Message Broker** | Kafka 7.6.1 | user-service (producer), debate-service (consumer) |
| **Config** | Spring Cloud Config (native) | All services |
| **Discovery** | Eureka (Netflix) | All services |

---

## Authentication Flow

```
Client → JWT → Gateway validates → adds headers (X-User-Id, X-User-Email, X-User-Roles, X-Gateway-Secret)
    → Downstream HeaderAuthFilter verifies X-Gateway-Secret → reads X-User-* → UserPrincipal → SecurityContext
    → Controller: @AuthenticationPrincipal UserPrincipal currentUser
```

- `/auth/**` routes: public, no JWT check, forwarded as-is to user-service
- `JwtService`: api-gateway (validate), user-service (generate only)
- debate-service: **NO JwtService** — HeaderAuthFilter only

---

## Tech Stack

| Technology | Version | Usage |
|-----------|----------|----------|
| Spring Boot | 4.0.5 | Framework |
| Spring Cloud | 2025.1.1 | Gateway + Config + Eureka |
| Java | 21 | Language |
| PostgreSQL | 17 | Primary DB (per service) |
| MongoDB | 7.0 | Read store (debate-service) |
| Redis | 7 | Cache + presence (debate-service) |
| Kafka | 7.6.1 | Inter-service messaging |
| Flyway | managed | DB Migration (PG only) |
| MapStruct | 1.6.3 | DTO ↔ Entity mapping |
| Testcontainers | 1.20.4 | Integration tests |
| jjwt | 0.12.6 | JWT library |

---

## Global Architecture Rules

1. **Language:** Turkish responses
2. **No comments** in code unless explicitly requested
3. **record DTO**, Lombok, constructor injection, MapStruct
4. **No surprises:** No new dependencies without asking
5. **Cross-service FK YASAK** — debate-service stores plain `Integer` userId
6. **toResponse() YASAK** — MapStruct mappers only
7. **Exception grouping:** Domain handlers `@Order(1)`, catch-all `@Order()`
8. **Response DTOs + Cache DTOs** use `@Builder`
9. **MongoTemplate** only, no `MongoRepository` extend, aggregation pipeline only
10. **Redis:** Manual cache management, no `@Cacheable`, never source of truth
11. **Kafka:** user-service producer, debate-service consumer, JSON serialization
12. **Downstream auth:** Verify X-Gateway-Secret, read X-User-* headers, no JWT validation
13. **Separate DBs:** Each service has own PostgreSQL instance
14. **Config Server:** All configs in config-server, services import via `spring.config.import`
15. **Controller:** Never accesses repository, never exposes entities
16. **Entity:** `BaseEntity` → `createdAt`, `updatedAt`, `deleted`. ID: `Integer` + `IDENTITY`

---

## Inter-Service Communication

| Topic | Producer | Consumer | Events |
|-------|----------|----------|--------|
| `user.events` | user-service | debate-service | UserCreated, UserUpdated, ProfileUpdated, UserDeleted |

---

## Development Commands

```bash
# Build
cd user-service && ./mvnw.cmd clean package -DskipTests -B
cd debate-service && ./mvnw.cmd clean package -DskipTests -B
cd config-server && mvn clean package -DskipTests -B
cd api-gateway && mvn clean package -DskipTests -B

# Run (dev profile)
cd user-service && ./mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=dev
cd debate-service && ./mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=dev

# Docker (from monorepo root)
docker compose up -d postgres-user postgres-debate redis mongodb kafka zookeeper mail-dev
docker compose up -d config-server eureka-server
docker compose up -d api-gateway user-service debate-service

# Database reset (dev only)
cd debate-service && ./mvnw.cmd flyway:clean flyway:migrate
cd user-service && ./mvnw.cmd flyway:clean flyway:migrate
```

---

## Roadmap

### Phase 0 — Infrastructure ✅
### Phase 1 — User Service ✅
- [ ] Refresh token + Logout
- [ ] Password reset via email
- [ ] Unit + Integration tests

### Phase 2 — Debate Service Core ✅
- [x] HeaderAuthFilter (X-Gateway-Secret + X-User-* headers)
- [ ] **Kafka consumer for user events** (CRITICAL — MongoDB/Redis never populated)
- [ ] Rate limit filter/interceptor
- [ ] WebSocket (STOMP)

### Phase 3 — Testing (IN PROGRESS)
- [ ] user-service unit + integration tests
- [ ] debate-service unit + integration tests
- [ ] Kafka consumer IT tests

### Phase 4-8 — Spaces, Social, Media, Notifications, Agentic (NOT STARTED)

---

## Known Issues

| # | Issue | Priority |
|---|-------|----------|
| 1 | debate-service Kafka consumer henüz implement edilmedi | HIGH |
| 2 | DebateService.create() tek transaction'da 2 outbox event fırlatıyor | MEDIUM |
| 3 | RateLimitService implement edilmiş ama wired değil | LOW |
| 4 | RedisBroadcastListener pub/sub yapıyor ama tek server için gereksiz | LOW |
