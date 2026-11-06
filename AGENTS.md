# AGENTS.md — Contraz-API Microservices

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
| 11 | **Kafka:** Outbox + Debezium CDC. user-service, debate-service, file-service ve notification-service hem producer hem consumer olarak outbox'tan üretir ve kendi topic'lerini tüketir; file-service `user.events`, `club.events`, `moderation.file.events` topic'lerini consume eder. JSON serialization, `DefaultErrorHandler` (3 retry → DLT) |
| 12 | **Downstream auth:** X-Gateway-Secret doğrula, X-User-* header'larını oku, JWT yok |
| 13 | Her servis kendi PostgreSQL veritabanı ve rolüne sahip. Production'da file ve notification ayrı DB'lerle aynı PostgreSQL instance'ını paylaşır; user ve debate ayrı instance'larda kalır |
| 14 | Config Server: Tüm config'ler config-server'da, servisler `spring.config.import` ile alır |
| 15 | Controller asla repository'ye erişmez, asla entity expose etmez |
| 16 | Entity: `BaseEntity` → `createdAt`, `updatedAt`, `deleted`. ID: `Integer` + `IDENTITY` |
| 17 | **Flyway:** Şema değişiklikleri için gerektiğinde yeni version migration oluştur; uygulanmış migration'ları geriye dönük düzenleme |
| 18 | **MongoDB stream/filter YASAK** — Document liste alanlarına karşı Java stream/filter/anyMatch yok |
| 19 | **`@Transactional` import:** `org.springframework.transaction.annotation.Transactional` (jakarta değil) |
| 20 | **Logging:** Sadece İngilizce |
| 21 | **Import:** Inner class/enum tam path yazılmaz — `import static` veya `import` ile import edilip kısa isim kullanılır |
| 22 | **Boolean wrapper YASAK:** `Boolean.TRUE.equals(x)`, `Boolean.FALSE.equals(x)` kullanılmaz |
| 23 | **Event enrichment:** Debezium consumer'lar MongoDB okumaz — gerekli tüm veri event payload'da taşınır |
| 24 | **Cache bağımsızlığı:** Cache servisleri asla MongoDB'ye doğrudan erişmez. İstisna: `UserProfileCacheService` |
| 25 | **EAGER fetch yasağı:** `@OneToOne` her zaman `fetch = FetchType.LAZY` |
| 26 | **WebSocket STOMP:** Gateway proxy, downstream SecurityContext yok — AuthChannelInterceptor ile session attribute'tan SecurityContext'e set |
| 27 | **Inter-service REST YASAK:** Servisler arası sync REST çağrısı YOK — tüm iletişim Kafka event'leri ile. file-service debate file chain kaldırıldı, profil resmi `profile-picture.events` ile user-service'e bridge |
| 28 | **Voice chat (LiveKit):** Token + mic management REST üzerinden, gerçek ses LiveKit SFU üzerinden. OBSERVER moderator izniyle mic alabilir/publish edebilir |
| 29 | **JPQL/HQL projection:** Sorgu metninde Java fully qualified class path'i ve `select new ...(...)` constructor projection kullanılmaz. Çok alanlı sonuçlarda alias'lı `Tuple` kullanılır; yeniden kullanılabilir tipli bir sözleşme gerekiyorsa interface projection tercih edilir |

---

## 2. Servis Dizin Yapısı

| Servis | Port | Sorumluluk | Veritabanı |
|--------|------|------------|------------|
| config-server | 8888 | Merkezi konfigürasyon (native profile) | Yok |
| eureka-server | 8761 | Service discovery | Yok |
| api-gateway | 8080 | JWT validation, header enrichment, routing | Yok |
| user-service | 8081 | Auth, user CRUD, profile, social graph, Club/membership, email, moderation, OAuth (Google/Apple), legal acceptance, Kafka producer + consumer | PostgreSQL |
| debate-service | 8088 | Debate, Club scope, participant, vote, chat, argument, reaction, presence, voice, moderation (report/content action) | PG + MongoDB + Redis |
| file-service | 8082 | Profile picture and Club banner management via S3 presigned URLs | PostgreSQL + S3-compatible storage |
| notification-service | 8090 | Persistent notification inbox REST API + notification WebSocket delivery | PostgreSQL |

---

## 3. Teknolojiler

| Teknoloji | Versiyon | Kullanım |
|-----------|----------|----------|
| Spring Boot | 4.0.5 | Framework |
| Spring Cloud | 2025.1.1 | Gateway + Config + Eureka |
| Java | 21 | Dil |
| PostgreSQL | 17 | Primary DB (servis başına ayrı veritabanı; production file + notification aynı instance'ı paylaşır) |
| MongoDB | 7.0 | Read store (sadece debate-service) |
| Redis | 8 | Cache + presence + reaction-first-write |
| Kafka | 7.6.1 | Inter-service mesajlaşma |
| Flyway | managed | DB Migration (sadece PG) |
| MapStruct | 1.6.3 | DTO ↔ Entity mapping |
| Testcontainers | 1.21.4 | Integration testleri |
| jjwt | 0.12.6 | JWT kütüphanesi |
| AWS SDK v2 | 2.31.8 | S3-compatible storage (MinIO / Cloudflare R2) |
| Redis OM Spring | 2.0.5 | Redis document repository (debate-service) |
| LiveKit server SDK | io.livekit:livekit-server 0.10.0 | Voice room/token management (debate-service) |
| ICU4J | 74.2 | Emoji grafem cluster doğrulama + Unicode kategori kontrolü (debate-service reaction validator) |
| Grafana Alloy | 1.19.1 | OTLP tracing endpoint + Prometheus metrics koleksiyonu (`docker-compose.alloy.yaml` + `monitoring/alloy`; konfigürasyon `management.metrics`/`management.tracing`) |

### Authentication Flow

```
Client → JWT (sub=userId) → Gateway validate → header ekle (X-User-Id, X-User-Roles, X-Gateway-Secret)
    → Downstream HeaderAuthFilter X-Gateway-Secret doğrula → X-User-* oku → UserPrincipal → SecurityContext
    → Controller: @AuthenticationPrincipal UserPrincipal currentUser
```

### Inter-Service Communication

| Topic | Producer | Consumer | Error Handling |
|-------|----------|----------|----------------|
| `user.events` | user-service (`user`) | debate-service, file-service, notification-service (`notification-user-sync`) | 3 retry (2s) → DLT |
| `social.events` | user-service (`social`) | debate-service, notification-service | 3 retry (2s) → DLT |
| `club.events` | user-service (`club`) | debate-service, file-service, notification-service | 3 retry (2s) → DLT |
| `debate.events` | debate-service (`debate`) | debate-service, notification-service | 3 retry (2s) → DLT |
| `profile-picture.events` | file-service (`profile-picture`) | user-service | 3 retry (2s) → DLT |
| `club-banner.events` | file-service (`club-banner`) | user-service | 3 retry (2s) → DLT |
| `notification.events` | notification-service (`notification`) | notification-service | 3 retry (2s) → DLT |
| `moderation.events` | user-service + debate-service outbox | user-service (`user-moderation-sync`), notification-service (`notification-moderation-sync`) | 3 retry (2s) → DLT |
| `moderation.debate.events` | user-service | debate-service (`debate-moderation-content-sync`) | 3 retry (2s) → DLT |
| `moderation.file.events` | user-service | file-service (`file-moderation-content-sync`) | 3 retry (2s) → DLT |

> DLT naming: her topic'in DLT'si `<topic>.DLT` şeklindedir (ör. `user.events.DLT`).

### Development Commands

> **ZORUNLU:** Build/test komutları için her zaman `scripts/dev.sh` kullan. Subagent'lar başka Maven komutu çalıştırmaz.

```bash
# Build (clean compile, skip tests)
scripts/dev.sh compile debate-service
scripts/dev.sh compile all

# Test (clean test, all tests)
scripts/dev.sh test debate-service
scripts/dev.sh test all

# Sadece unit testler (*Test.java)
scripts/dev.sh test-unit debate-service

# Sadece integration testler (*IT.java)
scripts/dev.sh test-it debate-service

# Pattern matching testler
scripts/dev.sh test-pattern "*Voice*" --service debate-service
scripts/dev.sh test-pattern "*Vote*,*Participant*" --service debate-service

# Test compile (testleri derle, çalıştırma)
scripts/dev.sh test-compile debate-service

# Package (jar üret, skip tests)
scripts/dev.sh package debate-service
scripts/dev.sh package-verify debate-service

# Docker (from monorepo root)
docker compose -f docker-compose.infra.yaml up -d postgres-user postgres-debate postgres-shared app-redis mongodb kafka
docker compose up -d config-server eureka-server
docker compose up -d api-gateway user-service debate-service file-service notification-service

# Database reset (dev only, human-run; agents must not execute)
cd debate-service && ./mvnw.cmd flyway:clean flyway:migrate
```

Services: `debate-service`, `user-service`, `file-service`, `notification-service`, `api-gateway`, `config-server`, `eureka-server`, `all`

---

### Codex Subagent Workflow

| Rol | Model | Reasoning | Kullanım |
|-----|-------|-----------|----------|
| architect | gpt-5.6-terra | medium | Yalnız geniş ve yüksek riskli mimari kararlar |
| builder | gpt-5.6-terra | medium | Yalnız geniş production uygulaması |
| reviewer | gpt-5.6-terra | low | Yalnız somut yüksek riskli review |
| debugger | gpt-5.6-terra | low | Yalnız hedefli ve çözülememiş kök neden analizi |
| test-writer | gpt-5.6-terra | none | Yalnız karmaşık veya kritik test kapsamı |

- Varsayılan akış tek agent'tır. Ana agent küçük ve orta kapsamlı işleri doğrudan analiz eder, uygular ve hedefli testlerle doğrular.
- Subagent yalnızca kullanıcı açıkça istediğinde veya iş bağımsız paralel çalışmadan somut fayda sağladığında kullanılır. Sıralı rol zinciri varsayılan değildir.
- `architect` yalnızca servis sınırı, kalıcı veri modeli, event sözleşmesi, transaction sınırı, güvenlik mimarisi veya birden fazla servisi etkileyen riskli refactor için kullanılır.
- `reviewer` rutin değişikliklerde çağrılmaz. Veri kaybı, auth, concurrency, cross-service event uyumluluğu, migration veya geniş refactor riski varsa tek bir kapıda kullanılır; aynı işte hem plan hem kod review ancak ayrı ve somut risk varsa yapılır.
- `debugger` yalnızca kök nedeni ana agent tarafından hedefli incelemeyle kanıtlanamayan somut hata, race condition, veri tutarsızlığı veya performans regresyonunda kullanılır.
- `builder` yalnızca delegasyon gerektiren geniş production değişikliklerinde kullanılır. `test-writer` yeni veya karmaşık davranış, kritik regresyon riski ya da kullanıcının test talebi varsa kullanılır; basit testleri ana agent yazar.
- Ana agent her subagent'a kabul edilen kapsamı, ilgili dosyaları, riskleri ve gerekli kuralları aktarır. Subagent araştırmayı bu sınırın dışına taşımaz ve kısa, uygulanabilir özet döndürür.
- `architect`, `reviewer` ve `debugger` salt okunur çalışır. `builder` production kodu, config ve migration değiştirir. `test-writer` yalnızca `src/test` altında değişiklik yapar.
- Yazma yapan agent'lar paralel çalıştırılmaz. Bağımsız salt-okunur incelemeler gerektiğinde en fazla iki agent paralel çalıştırılır.
- Subagent'lar başka subagent çağırmaz; tüm delegasyon ana agent üzerinden yapılır.
- Agent yalnızca kapsamı için geçerli service-level `AGENTS.md` ve `.agents/skills` talimatlarını okur.
- Build ve test komutları yalnızca `scripts/dev.sh` üzerinden çalıştırılır; önce en dar ilgili komut seçilir.

---

## 4. Fazlar

| Faz | İçerik | Durum |
|-----|--------|-------|
| Phase 0 | Infrastructure: Config, Eureka, Gateway, Docker | ✅ |
| Phase 1 | User Service: Auth, CRUD, profile, email, Kafka | ✅ |
| Phase 2 | Debate Core: CRUD, participant, vote, outbox, MongoDB, Redis | ✅ |
| Phase 3 | EventType refactor, bug fixes | ✅ |
| Phase 4 | Redis Lazy Cache, Kafka Consumer, Document Normalization, Reactions, CDC | ✅ |
| Phase 5 | Tests, Swagger, Rate Limit, Production Readiness | ✅ |
| Phase 6 | Event Enrichment, EAGER→LAZY, PG Index, N+1 fix, Lua atomic, Pipeline | ✅ |
| Phase 7 | Performance: Redis OM migration, Reaction bulk sync | ✅ |
| Phase 8 | WebSocket: STOMP tabanlı real-time iletişim, depletion timer | ✅ |
| Phase 9 | File Service: S3 presigned URLs, profile pictures and Club banner | ✅ |
| Phase 10 | User debate lookup: creator filter, participated endpoint | ✅ |
| Phase 11 | LiveKit voice chat: token, mic management REST endpoints | ✅ |
| Phase 12 | file-service cleanup: debate file chain removed, profile-picture event bridge to user-service | ✅ |
| Phase 13 | Club: user-service canonical Club/membership, debate local projection and CLUB scope, banner event flow, notification integration | ✅ |
| Phase 14 | File-service exception normalization: common file errors for profile picture and Club banner | ✅ |
| Phase 15 | Moderation & reporting: report CRUD, content actions, moderation event routing | ✅ |
| Phase 16 | OAuth (Google/Apple) + legal acceptance & age gate | ✅ |
| Phase 17 | LiveKit voice capacity limits, free-form emoji reactions (Redis-truth), content limits | ✅ |

---

## 5. Test Özeti

- **user-service:** 386 test (290 unit [40 sınıf] + 96 IT [8 sınıf])
- **debate-service:** 1182 test (927 unit [81 sınıf] + 255 IT [22 sınıf])
- **file-service:** 122 test (104 unit [18 sınıf] + 18 IT [3 sınıf])
- **notification-service:** 79 test (45 unit [18 sınıf] + 34 IT [4 sınıf])
- **api-gateway:** 33 test (26 unit [7 sınıf] + 7 IT [2 sınıf])

### Social Graph ve Debate Access Durumu

- Aşama 4 block erişim kontrolleri join, invite, approve, WebSocket, LiveKit ve listeleme akışlarında uygulanmıştır.
- Invite hedefi hem creator hem de inviter ile blok ilişkisi açısından kontrol edilir.
- KICKED participant yeniden join veya invite ile erişim kazanamaz; yalnızca creator/moderator `unkickParticipant` ile durumu `LEFT` yapabilir.
- `ParticipantNotKickedException` ve `KickedParticipantException` debate-service exception handler içinde business error code ile eşlenmiştir.
- Club'lar tüm kullanıcılar tarafından okunabilir; `PRIVATE` görünürlük yalnız join sonucunu `JOIN_REQUESTED` yapar.
- Club'tan kicked kullanıcı genel debate listelerini okuyabilir; CLUB debate detayını accepted debate participant değilse okuyamaz. Accepted olmadığı için doğrudan join olamaz; request/invite akışları ayrıdır.
- `GET /debates` ve `GET /debates/live` genel listelerdir; club scope için ek liste kısıtlaması yoktur.
- Kullanıcı hesabı silindiğinde user-service membership FK'leri cascade ile temizlenir; Club kaydı creatorUserId plain değer olduğu için açık kalır.

---

## 6. Bilinen Sorunlar

### Production (Prod geçişinde yapılacak)

| Sorun | Öncelik |
|-------|---------|
| Kafka topic'lerin prod'da manuel/toptan oluşturulma paritesi doğrulanmalı — dev compose'da `KAFKA_AUTO_CREATE_TOPICS_ENABLE=false`; prod broker varsayılan paritesi kontrol edilmeli | MEDIUM |
| Bootstrap sync mekanizması yok — mevcut user'lar MongoDB'de orphan | LOW |

### Race Condition (Kabul edildi)

| Sorun | Koruma |
|-------|--------|
| `castVote` concurrent double vote → 500 | UNIQUE constraint koruyor; WS üzerinden 409 eşlemesi planlanmadı — mevcut davranış REST 500 olarak kalır |
| `join` concurrent duplicate → 500 | UNIQUE constraint koruyor; WS üzerinden 409 eşlemesi planlanmadı — mevcut davranış REST 500 olarak kalır |

---

## 7. Data Flow Patterns

| Pattern | Akış | Kullanım |
|---------|------|----------|
| **PG-First** | Write → PG + Outbox → Debezium → Kafka → Consumer (MongoDB/Redis) | Debate, Participant, Vote |
| **Mongo-First** | Write → MongoDB direkt | Argument, Chat |
| **Redis-First** | Write → Redis (LIVE; free-form Unicode emoji, cell-based cap) → SEAL → lifecycle flush reconciliation → MongoDB | Reaction |
| **Read** | GET → Redis → miss → MongoDB aggregation | Tüm read endpoint'leri |
| **Club sync** | user-service PG → Debezium → `club.events` → local PG/read-side consumers | Club ve membership projection'ları |
| **Club banner** | file-service PG + S3 → Debezium → `club-banner.events` → user-service | Club banner ref senkronizasyonu |

### Club read model sözleşmesi

Debate-service `DebateSessionDocument.club` ve Redis `LiveDebateDocument` içinde yalnız club id, title ve banner snapshot'ı taşır. Live debate listesi Redis cache üzerinden okunur; cache'e club description, rules, visibility veya deleted alanları yazılmaz. `ClubUpdatedEvent`, mevcut `debate-club-sync` consumer group'unda local PostgreSQL projection'ını, MongoDB debate snapshot'larını ve Redis'teki live debate snapshot'larını günceller.
