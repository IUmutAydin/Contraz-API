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
| 22 | **Boolean wrapper YASAK:** `Boolean.TRUE.equals(x)`, `Boolean.FALSE.equals(x)` kullanılmaz |
| 23 | **Event enrichment:** Debezium consumer'lar MongoDB okumaz — gerekli tüm veri event payload'da taşınır |
| 24 | **Cache bağımsızlığı:** Cache servisleri (DebateLive, Participant, Vote, Reaction, Presence) asla MongoDB'ye doğrudan erişmez. İstisna: `UserProfileCacheService` (MongoDB source of truth) |
| 25 | **EAGER fetch yasağı:** `@OneToOne` default EAGER'dır — her zaman `fetch = FetchType.LAZY` belirt |

---

## 2. Servis Dizin Yapısı

```
C:\Debate-App\
├── AGENTS.md                          ← Bu dosya
├── .env                               ← Shared env vars
├── docker-compose.yml                 ← Tüm servisler + altyapı
├── config-server/                     ← Spring Cloud Config Server (8888)
├── eureka-server/                     ← Netflix Eureka (8761)
├── api-gateway/                       ← Spring Cloud Gateway WebFlux (8080)
├── user-service/                      ← User/Auth microservice (8081)
└── debate-service/                    ← Debate microservice (8088)
```

| Servis | Port | Sorumluluk | Veritabanı |
|--------|------|------------|------------|
| config-server | 8888 | Merkezi konfigürasyon (native profile) | Yok |
| eureka-server | 8761 | Service discovery | Yok |
| api-gateway | 8080 | JWT validation, header enrichment, routing | Yok |
| user-service | 8081 | Auth, user CRUD, profile, email, Kafka producer | PostgreSQL |
| debate-service | 8088 | Debate, participant, vote, chat, argument, reaction, presence | PG + MongoDB + Redis |

---

## 3. Teknolojiler

| Teknoloji | Versiyon | Kullanım |
|-----------|----------|----------|
| Spring Boot | 4.0.5 | Framework |
| Spring Cloud | 2025.1.1 | Gateway + Config + Eureka |
| Java | 21 | Dil |
| PostgreSQL | 17 | Primary DB (servis başına ayrı) |
| MongoDB | 7.0 | Read store (sadece debate-service) |
| Redis | 7 | Cache + presence + reaction-first-write |
| Kafka | 7.6.1 | Inter-service mesajlaşma |
| Flyway | managed | DB Migration (sadece PG) |
| MapStruct | 1.6.3 | DTO ↔ Entity mapping |
| Testcontainers | 1.20.4 | Integration testleri |
| jjwt | 0.12.6 | JWT kütüphanesi |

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

- `/auth/**` route'lar: public, JWT kontrolü yok
- `JwtService`: api-gateway (validate), user-service (sadece generate)
- debate-service: **JwtService YOK** — sadece HeaderAuthFilter

### Inter-Service Communication

| Topic | Producer | Consumer | Events | Error Handling |
|-------|----------|----------|--------|----------------|
| `user.events` | user-service | debate-service | UserCreated, UserUpdated, ProfileUpdated, UserSoftDeleted, UserDeleted | `DefaultErrorHandler` (3 retry, 2s backoff) → DLT |
| `debate.events` | debate-service | debate-service (3 consumer groups) | 24 event type | `DefaultErrorHandler` (3 retry, 2s backoff) → DLT |

### Development Commands

```bash
# Build
cd user-service && .\mvnw.cmd clean package -DskipTests -B
cd debate-service && .\mvnw.cmd clean package -DskipTests -B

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

## 4. Fazlar

| Faz | İçerik | Durum |
|-----|--------|-------|
| Phase 0 — Infrastructure | Config, Eureka, Gateway, Docker compose | ✅ |
| Phase 1 — User Service | Auth, CRUD, profile, email, Kafka producer | ✅ |
| Phase 1.5 — Token Security | Owner check, collision-safe generation, cleanup scheduler | ✅ |
| Phase 2 — Debate Core | CRUD, participant, vote, outbox, MongoDB, Redis | ✅ |
| Phase 3 — EventType & Bug Fixes | Enum refactor, JPQL fix, listener düzeltmeleri | ✅ |
| Phase 4 — Redis Lazy Cache | `UserProfileCacheService.getOrLoad()` | ✅ |
| Phase 5 — Kafka Consumer | `UserEventConsumer` → MongoDB + Redis sync, DLT | ✅ |
| Phase 5.5 — Document Normalization | Wrapper docs → ayrı collections | ✅ |
| Phase 5.6 — Redis-First Reactions | LIVE→Redis, COMPLETED→MongoDB, scheduled flush | ✅ |
| Phase 5.7 — profilePictureId | UserEmbed + DTO'lara PP, Kafka sync | ✅ |
| Phase 5.8 — Debezium CDC | OutboxProcessor kaldırıldı, Debezium CDC | ✅ |
| Phase 6 — Tests | Unit + Integration tüm servisler | ✅ |
| Phase 6.5 — Swagger | Gateway aggregation, secrets hardening | ✅ |
| Phase 7 — Rate Limit | Redis fixed window counter, config-driven | ✅ |
| Phase 7.5 — Production Readiness | P0-P2 fixes, username/birthDate, password validation | ✅ |
| Phase 7.6 — Event Enrichment | Debate events zenginleştirme, Redis consumer Mongo-bağımsız, Creator kaldırma, CacheMapper event→cache | ✅ |
| Phase 7.7 — EAGER→LAZY & PG Index | OneToOne LAZY fix, debate_participants/votes/tokens composite index | ✅ |
| Phase 7.8 — Perf: N+1 & Pipeline | Participant count batch, Redis pipelining, ReactionCache multiGet, Lua atomic, text index, race fixes | ✅ |
| Phase 8 — WebSocket | STOMP tabanlı real-time iletişim | Planlandı |

---

## 5. Test Özeti

- **user-service:** 49 test (13 unit + 2 security + 4 mapper + 7 refresh + 23 service + 8 integration)
- **debate-service:** ~300+ test (26 unit + 13 integration/Kafka IT + 8 config)

---

## 6. Güncel Sorunlar

### Production Config (Prod geçişinde yapılacak)

| # | Sorun | Öncelik |
|---|-------|---------|
| 1 | Debezium connector hardcoded `admin/1234` — dedicated replication user + secret management gerekli | MEDIUM |
| 2 | Kafka `auto.create.topics.enable=true` — prod'da `false` olmalı | MEDIUM |
| 3 | Kafka producer/consumer tuning (`max.poll.records`, `linger.ms`, `batch.size`) | LOW |
| 4 | Bootstrap sync mekanizması yok — mevcut user'lar MongoDB'de orphan kalır | LOW |

### Çözülen (Phase 7.6 — 7.8)

| # | Sorun | Çözüm |
|---|-------|-------|
| 1 | Redis consumer Mongo-bağımlı race condition | Event enrichment, cache servisleri Mongo-bağımsız |
| 2 | CachedLiveDebate creator tekrarı | Creator kaldırıldı, participant cache + UserProfileCacheService |
| 3 | EAGER fetch (User.profile, UserProfile.user, Debate.outcome) | `FetchType.LAZY` |
| 4 | PG index eksiklikleri | 5 composite index |
| 5 | N+1 participant count | Batch MongoDB aggregation |
| 6 | PresenceService heartbeat | 3x `put()` → `putAll()` |
| 7 | ReactionCacheService Mongo bağımlılığı + perf | `resolveUserEmbed` kaldırıldı, `multiGet`, batch `delete` |
| 8 | MongoDB debate_sessions çift index | Merge `{status,visibility,createdAt}` |
| 9 | UserProfileCacheService.getOrLoadBatch N Redis + N Mongo | Pipeline + batch `findByUserIdIn` |
| 10 | addReaction race condition + perf | Lua `EVAL` atomic script |
| 11 | resolveTags duplicate tag 500 | `save()` kaldırıldı, var olmayan tag geçilir |
| 12 | Debate double-start/end race | `@Modifying UPDATE WHERE status IN` atomic |
| 13 | MongoDB regex COLLSCAN | `@TextIndexed` + `$text` query |

### Performans (WS fazı)

| # | Sorun | Öncelik | Dosya |
|---|-------|---------|-------|
| PF-1 | ReactionSyncProcessor per-item resolveUserEmbed + MongoDB write | HIGH | `ReactionSyncProcessor.java:75-125` |

### Race Conditions (WS fazı — Lua script ile)

| # | Sorun | Öncelik | Dosya |
|---|-------|---------|-------|
| RC-1 | `addReaction` non-atomic check-then-act → duplicate reaction | HIGH | `ReactionCacheService.java:43` |
| RC-2 | `resolveTags()` concurrent duplicate tag → 500 | MEDIUM | `DebateService.java:216` |
| RC-3 | `Debate` entity'de `@Version` yok — double-start/end race | MEDIUM | `Debate.java` |
| RC-4 | `castVote` concurrent double vote → 500 | LOW | `VoteService.java:31` |
| RC-5 | `join` concurrent duplicate → 500 | LOW | `ParticipantService.java:32` |

### Çözüldü (Race condition)

| # | Sorun | Çözüm |
|---|-------|-------|
| 1 | `addReaction` duplicate | Lua atomik script |
| 2 | `resolveTags` duplicate | `save()` kaldırıldı |
| 3 | Debate double-start/end | SQL `UPDATE WHERE status IN` |
