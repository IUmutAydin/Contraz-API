# AGENTS.md — Debate App Microservices

> AI agent'ları için proje kılavuzu. Kararlar her zaman **gerçek kod** baz alınarak verilmeli.
> **Dil: Türkçe** — agent'lar Türkçe yanıt vermeli.
> **Yorum:** Kodda yorum yok, aksi istenmedikçe.

---

## 1. Kurallar

| # | Kural |
|---|-------|
| 1 | **Türkçe** yanıt, **İngilizce** commit mesajı |
| 2 | Kodda **yorum yok** (aksi istenmedikçe) |
| 3 | **record DTO**, Lombok, constructor injection, MapStruct |
| 4 | Yeni dependency **sormadan eklenmez** |
| 5 | **Cross-service FK YASAK** — debate-service sadece plain `Integer` userId tutar |
| 6 | **toResponse() YASAK** — sadece MapStruct mapper |
| 7 | Exception grouping: Domain handler `@Order(1)`, catch-all `@Order()` |
| 8 | Response DTO + Cache DTO → `@Builder` |
| 9 | **MongoTemplate** only, `MongoRepository` extend yok, sadece aggregation pipeline |
| 10 | **Redis:** Manuel cache, `@Cacheable` yok, asla source of truth değil |
| 11 | **Kafka:** Outbox + Debezium CDC tabanlı event dağıtımı. `OutboxProcessor` kaldırıldı, Debezium PostgreSQL logical replication ile outbox_events'i Kafka'ya publish eder. Topic'ler `NewTopic` bean ile tanımlanır. user-service producer, debate-service hem producer hem consumer (user.events + debate.events), JSON serialization, `DefaultErrorHandler` (3 retry → DLT) |
| 12 | **Downstream auth:** X-Gateway-Secret doğrula, X-User-* header'larını oku, JWT yok |
| 13 | Her servis kendi PostgreSQL instance'ına sahip |
| 14 | Config Server: Tüm config'ler config-server'da, servisler `spring.config.import` ile alır |
| 15 | Controller asla repository'ye erişmez, asla entity expose etmez |
| 16 | Entity: `BaseEntity` → `createdAt`, `updatedAt`, `deleted`. ID: `Integer` + `IDENTITY` |
| 17 | **Flyway:** Gerekli değilse yeni versiyon oluşturma — mevcut migration'ı düzenle |
| 18 | **MongoDB stream/filter YASAK** — Document liste alanlarına karşı Java stream/filter/anyMatch yok |
| 19 | **`@Transactional` import:** `org.springframework.transaction.annotation.Transactional` (jakarta değil) |
| 20 | **Logging:** Sadece İngilizce |
| 21 | **Import:** Inner class/enum tam path yazılmaz — `import static` veya `import` ile import edilip kısa isim kullanılır |
| 22 | **Boolean wrapper YASAK:** `Boolean.TRUE.equals(x)`, `Boolean.FALSE.equals(x)` kullanılmaz. Spring `Boolean` dönerse direkt if koşuluna yazılır: `if (ops.hasKey(...))` |

---

## 2. Servis Dizin Yapısı

```
C:\Debate-App\
├── AGENTS.md                          ← Bu dosya (genel kurallar + servis tanıtımları)
├── .env                               ← Shared env vars
├── docker-compose.yml                 ← Tüm servisler + altyapı
│
├── config-server/                     ← Spring Cloud Config Server (8888)
│   └── AGENTS.md
│
├── eureka-server/                     ← Netflix Eureka (8761)
│   └── AGENTS.md
│
├── api-gateway/                       ← Spring Cloud Gateway WebFlux (8080)
│   └── AGENTS.md
│
├── user-service/                      ← User/Auth microservice (8081)
│   └── AGENTS.md
│
└── debate-service/                    ← Debate microservice (8088)
    └── AGENTS.md
```

### Servis Tanıtımları

| Servis | Port | Sorumluluk | Veritabanı | AGENTS.md |
|--------|------|------------|------------|-----------|
| **config-server** | 8888 | Merkezi konfigürasyon (native profile) | Yok | [`config-server/AGENTS.md`](config-server/AGENTS.md) |
| **eureka-server** | 8761 | Service discovery (Netflix Eureka) | Yok | [`eureka-server/AGENTS.md`](eureka-server/AGENTS.md) |
| **api-gateway** | 8080 | JWT validation, header enrichment, routing | Yok | [`api-gateway/AGENTS.md`](api-gateway/AGENTS.md) |
| **user-service** | 8081 | Auth, user CRUD, profile, email, Kafka producer | PostgreSQL (`user_db`) | [`user-service/AGENTS.md`](user-service/AGENTS.md) |
| **debate-service** | 8088 | Debate, participant, vote, chat, argument, presence, outbox | PG + MongoDB + Redis | [`debate-service/AGENTS.md`](debate-service/AGENTS.md) |

---

## 3. Teknolojiler

| Teknoloji | Versiyon | Kullanım |
|-----------|----------|----------|
| Spring Boot | 4.0.5 | Framework |
| Spring Cloud | 2025.1.1 | Gateway + Config + Eureka |
| Java | 21 | Dil |
| PostgreSQL | 17 | Primary DB (servis başına ayrı) |
| MongoDB | 7.0 | Read store (sadece debate-service) |
| Redis | 7 | Cache + presence + reaction-first-write (sadece debate-service) |
| Kafka | 7.6.1 | Inter-service mesajlaşma |
| Flyway | managed | DB Migration (sadece PG) |
| MapStruct | 1.6.3 | DTO ↔ Entity mapping |
| Testcontainers | 1.20.4 | Integration testleri |
| jjwt | 0.12.6 | JWT kütüphanesi |

---

## 4. Servis İçeriği Hakkında Özet

### Shared Infrastructure

| Katman | Teknoloji | Kullanan Servisler |
|--------|-----------|-------------------|
| Transactional | PostgreSQL 17 | user-service, debate-service (ayrı instance) |
| Read Store | MongoDB 7.0 | debate-service |
| Cache + Temp State | Redis 7 | debate-service |
| Message Broker | Kafka 7.6.1 | user-service (producer), debate-service (consumer) |
| Config | Spring Cloud Config (native) | Tüm servisler |
| Discovery | Eureka (Netflix) | Tüm servisler |

### Authentication Flow

```
Client → JWT → Gateway validate → header ekle (X-User-Id, X-User-Email, X-User-Roles, X-Gateway-Secret)
    → Downstream HeaderAuthFilter X-Gateway-Secret doğrula → X-User-* oku → UserPrincipal → SecurityContext
    → Controller: @AuthenticationPrincipal UserPrincipal currentUser
```

- `/auth/**` route'lar: public, JWT kontrolü yok, user-service'e direkt iletilir
- `GET /auth/check-username`: public, username availability check
- `JwtService`: api-gateway (validate), user-service (sadece generate)
- debate-service: **JwtService YOK** — sadece HeaderAuthFilter

### Inter-Service Communication

| Topic | Producer | Consumer | Events | Error Handling |
|-------|----------|----------|--------|----------------|
| `user.events` | user-service | debate-service | UserCreated, UserUpdated, ProfileUpdated, UserSoftDeleted, UserDeleted | `DefaultErrorHandler` (3 retry, 2s backoff) → DLT (`user.events.DLT`) |
| `debate.events` | debate-service | debate-service | DebateCreated, DebateUpdated, DebateStarted, DebateCompleted, DebateCancelled, DebateDeleted, ParticipantJoined/Invited/Accepted/Declined/Left/Kicked/JoinRequested/ModeratorAssigned/ModeratorRemoved/SideChanged, VoteCast | `DefaultErrorHandler` (3 retry, 2s backoff) → DLT |

### Development Commands

```bash
# Build
cd user-service && .\mvnw.cmd clean package -DskipTests -B
cd debate-service && .\mvnw.cmd clean package -DskipTests -B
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

## 5. Uygulanması Planlanan Kısımlar

| Faz | İçerik | Durum |
|-----|--------|-------|
| Phase 0 — Infrastructure | Config, Eureka, Gateway, Docker compose | ✅ |
| Phase 1 — User Service | Auth, CRUD, profile, email, Kafka producer | ✅ |
| Phase 1.5 — Token Security | Owner check, collision-safe generation, cleanup scheduler, partial unique index | ✅ |
| Phase 2 — Debate Core | CRUD, participant, vote, outbox, MongoDB, Redis | ✅ |
| Phase 3 — EventType & Bug Fixes | Enum refactor, JPQL fix, listener düzeltmeleri | ✅ |
| Phase 4 — Redis Lazy Cache | `UserProfileCacheService.getOrLoad()` | ✅ |
| Phase 5 — Kafka Consumer | `UserEventConsumer` → MongoDB + Redis sync, `DefaultErrorHandler` + DLT | ✅ |
| Phase 5.5 — Document Normalization | Wrapper docs → ayrı collections (messages, arguments, reactions) | ✅ |
| Phase 5.6 — Redis-First Reactions | LIVE→Redis write/read, COMPLETED→MongoDB, scheduled flush | ✅ |
| Phase 5.7 — profilePictureId | UserEmbed + tüm DTO'lara PP eklendi, Kafka ile sync | ✅ |
| Phase 5.8 — Debezium CDC | OutboxProcessor kaldırıldı, Debezium CDC ile outbox→Kafka, Docker containerization, dev/prod scripts | ✅ |
| Phase 6 — Tests | Unit + Integration tüm servisler | ✅ |
| Phase 6.5 — Swagger | Gateway aggregation, secrets hardening | ✅ |
| Phase 7 — Rate Limit | RateLimitService — Redis fixed window counter, config-driven, fully wired | ✅ |
| Phase 7.5 — Production Readiness | P0-P2 bug fixes (reaction data loss, presence TTL, Kafka concurrency, HikariCP, lock leak, LAZY tags, batch query, Kafka replication, DLT beans, connection pools) + username/birthDate registration + password validation | ✅ |
| Phase 8 — WebSocket | STOMP tabanlı real-time iletişim | Planlandı |

---

## 6. Test Özeti

### Mevcut Durum

- **user-service:** 49 test (13 unit + 2 security + 4 mapper + 7 refresh + 23 service)
- **debate-service:** 480 test (35 unit + 93 integration/Kafka IT + 8 config)

### Test Planı Özeti

| Servis | Unit Test | Integration Test | Container |
|--------|-----------|-----------------|-----------|
| user-service | AuthenticationService, UserService, JwtService, UserMapper, RefreshTokenService | AuthenticationController, UserController | PostgreSQL |
| debate-service | DebateService, ParticipantService, VoteService, ArgumentService, ChatService, ReactionService, ReactionCacheService, ReactionSyncProcessor, DebateCacheService, UserProfileSyncService, OutboxHelper | Tüm controller'lar + Kafka consumer'lar | PG + MongoDB + Redis + Kafka |

Detaylı test planları her servisin kendi AGENTS.md dosyasında.

---

## 7. Güncel Sorunlar ve Buglar

### Altyapı

| # | Sorun | Öncelik | Sorumlu Servis |
|---|-------|---------|----------------|
| 1 | Debezium connector hardcoded `admin/1234` credentials — prod'da dedicated replication user + secret management gerekli | MEDIUM | Altyapı |
| 2 | Kafka `auto.create.topics.enable=true` — prod'da `false` olmalı | MEDIUM | Altyapı |
| 3 | Kafka producer/consumer tuning params eksik (`max.poll.records`, `linger.ms`, `batch.size`) | LOW | Her iki servis |

### Race Conditions (Bilinen, WS fazında çözülecek)

| # | Sorun | Öncelik | Dosya |
|---|-------|---------|-------|
| 4 | `addReaction` non-atomic check-then-act — concurrent duplicate reaction, Redis count yanlış olur | HIGH | `ReactionCacheService.java:43` |
| 5 | `resolveTags()` concurrent duplicate tag creation → `DataIntegrityViolationException` 500 | HIGH | `DebateService.java:216` |
| 6 | `Debate` entity'de `@Version` yok — double-start/double-end race | HIGH | `Debate.java` |
| 7 | `castVote` + `join` concurrent duplicate → constraint violation 500 | MEDIUM | `VoteService.java:31`, `ParticipantService.java:32` |

### Performans (Bilinen, WS fazında çözülecek)

| # | Sorun | Öncelik | Dosya |
|---|-------|---------|-------|
| 8 | Debate list page N+1 participant count — en çok erişilen endpoint | HIGH | `DebateQueryService.java:50` |
| 9 | addReaction 8+ non-pipelined Redis komutu | HIGH | `ReactionCacheService.java:37-66` |
| 10 | ReactionSyncProcessor per-item resolveUserEmbed + per-item MongoDB write | HIGH | `ReactionSyncProcessor.java:75-125` |
| 11 | Heartbeat 6 non-pipelined Redis komutu | HIGH | `PresenceService.java:31-39` |
| 12 | getOrLoadBatch N Redis + N MongoDB individual query | HIGH | `UserProfileCacheService.java:87` |
| 13 | MongoDB regex search text index olmadan — COLLSCAN (bilinen kısıtlama, Discovery #20) | HIGH | `DebateSessionMongoRepository.java:46` |
