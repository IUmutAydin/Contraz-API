# AGENTS.md — debate-service

> Port: 8088 | Package: `com.founder.debateapp` | DB: PostgreSQL (`debate_db`) + MongoDB + Redis
> Kafka: **Consumer only** — `user.events` topic
> **NO JwtService** — sadece HeaderAuthFilter

---

## 1. Kurallar

- **HeaderAuthFilter only** — JwtService yok. X-Gateway-Secret doğrula, X-User-* oku
- `UserPrincipal` — `record(Integer id, String email, Collection authorities)`
- `currentUser.id()` → Integer userId (tüm servislerde bu kullanılır)
- **Cross-service FK YASAK** — tüm user referansları plain `Integer`
- **MongoTemplate** only, `MongoRepository` extend yok, sadece aggregation pipeline
- **MongoDB stream/filter YASAK** — Document liste alanlarına karşı Java stream/filter/anyMatch yok. MongoTemplate `exists()`, aggregation veya `elemMatch` kullan
- **Redis:** Manuel cache, `@Cacheable` yok, asla source of truth değil
- **UserEmbed enrichment:** Listener'lar MongoDB'den `UserProfileDocument` okuyarak user isimlerini doldurur
- **SyncErrorHandler:** 4 listener dosyası da merkezi `syncErrorHandler.handle()` kullanır
- **EventType:** Her enum değeri kendi `Class<?> eventClass` field'ını taşır (ayrı map yok)
- **Oy kuralı:** SADECE `side=OBSERVER` ve `status=ACCEPTED` participant oy verebilir
- **ParticipantSide:** FOR, AGAINST, OBSERVER (MODERATOR kaldırıldı — role ayrı)
- **Deleted user:** PG dokunulmaz, MongoDB UserEmbed → `[Deleted User]`, Redis invalidate

---

## 2. Servis Dizin Yapısı

```
com.founder.debateapp/
├── DebateAppApplication.java
├── config/
│   ├── BeanConfig.java                    ← Bean tanımları
│   ├── MongoConfig.java                   ← MongoDB ayarları
│   ├── RedisConfig.java                   ← Redis ayarları
│   └── RedisProperties.java               ← Redis TTL config
├── controller/
│   ├── debate/
│   │   ├── DebateController.java          ← CRUD, lifecycle (start/end/cancel)
│   │   ├── DebateParticipantController.java ← Join/invite/accept/leave/kick/moderator
│   │   ├── DebateVoteController.java      ← Vote cast, vote counts
│   │   ├── DebateActionController.java    ← Argument CRUD + reactions
│   │   ├── DebateChatController.java      ← Chat send/edit/delete
│   │   └── DebateSessionController.java   ← Live session queries
│   └── presence/
│       └── PresenceController.java        ← Heartbeat + online users
├── document/
│   ├── debate/
│   │   ├── DebateSessionDocument.java     ← Tartışma session (debateId unique)
│   │   ├── DebateParticipantDocument.java ← Participant + event listesi
│   │   ├── DebateChatDocument.java        ← Chat mesajları
│   │   ├── DebateActionDocument.java      ← Argument + reaction
│   │   └── embed/
│   │       ├── ArgumentItem.java          ← Argument embed
│   │       ├── EventItem.java             ← Lifecycle event embed
│   │       ├── MessageItem.java           ← Chat mesaj embed
│   │       ├── ParticipantItem.java       ← Participant embed
│   │       ├── ReactionItem.java          ← Reaction embed
│   │       ├── SessionEmbed.java          ← Session özet embed
│   │       └── UserEmbed.java             ← User projeksiyonu
│   └── user/
│       └── UserProfileDocument.java       ← Kafka consumer upsert (userId unique)
├── dto/
│   ├── request/debate/                    ← 14 request record (Validation annotations)
│   └── response/debate/                   ← 12 response record (@Builder)
├── entity/
│   ├── BaseEntity.java                    ← createdAt, updatedAt, deleted
│   ├── debate/
│   │   ├── Debate.java                    ← creatorId (Integer), status, format, visibility
│   │   ├── DebateParticipant.java         ← userId (Integer), side, role, status
│   │   ├── Vote.java                      ← voterId (Integer), side
│   │   ├── Tag.java                       ← name, slug
│   │   ├── DebateOutcome.java             ← debateId, winningSide, totalFor, totalAgainst
│   │   ├── DebateFormat.java              ← ONE_VS_ONE, TEAM, FREE_FOR_ALL, PANEL
│   │   ├── DebateStatus.java              ← DRAFT, SCHEDULED, LIVE, COMPLETED, CANCELLED
│   │   ├── DebateVisibility.java          ← PUBLIC, INVITE_ONLY
│   │   ├── ParticipantRole.java           ← CREATOR, PARTICIPANT, MODERATOR
│   │   ├── ParticipantSide.java           ← FOR, AGAINST, OBSERVER
│   │   ├── ParticipantStatus.java         ← INVITED, JOIN_REQUESTED, ACCEPTED, DECLINED, KICKED, LEFT
│   │   ├── ReactionType.java              ← LIKE, DISLIKE, INSIGHTFUL, vb.
│   │   └── ResultType.java                ← FOR_WINS, AGAINST_WINS, DRAW
│   └── outbox/
│       ├── OutboxEvent.java               ← Outbox event entity
│       ├── EventType.java                 ← Her değerin kendi Class<?> eventClass field'ı
│       └── AggregateType.java             ← DEBATE, PARTICIPANT, VOTE, OUTCOME
├── event/                                 ← Merkezi event DTO'lar
│   ├── kafka/                             ← 5 Kafka consumer event record
│   │   ├── UserCreatedEvent.java          ← enabled alanı içerir
│   │   ├── UserUpdatedEvent.java          ← enabled alanı içerir
│   │   ├── ProfileUpdatedEvent.java
│   │   ├── UserSoftDeletedEvent.java
│   │   └── UserDeletedEvent.java
│   └── sync/                              ← 24 internal outbox event record (ileride produce edilebilir)
├── exception/
│   ├── error/debate/                      ← 16 domain exception
│   └── handler/
│       ├── BusinessErrorCodes.java        ← 400-416 arası debate error code'ları
│       ├── DebateExceptionHandler.java    ← @Order(1) domain handler
│       ├── GlobalExceptionHandler.java    ← @Order() catch-all
│       └── ExceptionResponse.java
├── mapper/
│   ├── DebateMapper.java                  ← Entity ↔ DTO
│   ├── CacheMapper.java                   ← Entity/Document ↔ Cache DTO
│   ├── DocumentMapper.java                ← Entity → Document, UserEmbed oluşturma
│   └── EventMapper.java                   ← Entity → Event record + Kafka event → UserProfileDocument
├── repository/
│   ├── debate/                            ← 5 JPA repository (Debate, Participant, Vote, Tag, Outcome)
│   ├── mongo/                             ← 5 MongoTemplate repository (extend yok)
│   │   ├── DebateActionMongoRepository.java     ← Argument + reaction queries
│   │   ├── DebateChatMongoRepository.java       ← Chat queries
│   │   ├── DebateParticipantMongoRepository.java ← Participant queries
│   │   ├── DebateSessionMongoRepository.java    ← Session queries
│   │   └── MongoUserProfileRepository.java      ← UserProfile CRUD + upsert + anonimleştirme
│   └── outbox/
│       └── OutboxEventRepository.java     ← Outbox event JPA
├── security/
│   ├── HeaderAuthFilter.java              ← X-Gateway-Secret doğrula
│   ├── UserPrincipal.java                 ← record(id, email, authorities)
│   └── SecurityConfig.java                ← HeaderAuthFilter config
└── service/
    ├── core/                              ← PG-First servisleri
    │   ├── debate/DebateService.java      ← CRUD, lifecycle, outbox publish
    │   ├── participant/ParticipantService.java ← Join/invite/accept/kick/leave/moderator
    │   └── vote/VoteService.java          ← Vote cast (OBSERVER-only)
    ├── document/                          ← Mongo-First servisleri
    │   └── debate/
    │       ├── ArgumentService.java       ← Argument CRUD (MongoDB direkt)
    │       ├── ChatService.java           ← Chat CRUD (MongoDB direkt)
    │       ├── ReactionService.java       ← Reaction ekleme (elemMatch duplicate prevention)
    │       ├── ParticipantDocumentService.java ← Participant document sorguları
    │       └── SessionService.java        ← Session document sorguları
    ├── query/
    │   └── DebateQueryService.java        ← Read orchestration (Redis → MongoDB)
    ├── redis/
    │   ├── DebateCacheService.java        ← Live debate cache
    │   ├── UserProfileCacheService.java   ← Lazy user profile cache
    │   ├── PresenceService.java           ← Heartbeat + online tracking
    │   ├── RateLimitService.java          ← Rate limit (wired değil)
    │   ├── RedisPublisher.java            ← Pub/sub broadcast
    │   └── cache/                         ← Cache DTO'lar (@Builder)
    │       ├── CachedLiveDebate.java
    │       ├── CachedParticipant.java
    │       └── CachedUserProfile.java
    └── sync/
        ├── listener/
        │   ├── SyncErrorHandler.java      ← Merkezi hata yönetimi
        │   ├── mongo/
        │   │   ├── MongoDebateSessionListener.java  ← Debate lifecycle → MongoDB
        │   │   └── MongoParticipantListener.java    ← Participant events → MongoDB
        │   └── redis/
        │       ├── RedisDebateCacheListener.java    ← Debate/participant → Redis cache
        │       └── RedisBroadcastListener.java      ← Pub/sub broadcast
        ├── outbox/
        │   ├── OutboxHelper.java          ← Event publish + outbox save
        │   └── OutboxProcessor.java       ← @Scheduled fallback processor
        └── user/
            └── UserProfileSyncService.java ← Kafka event → MongoDB + Redis sync (EventMapper kullanır)

src/main/resources/
├── application.yml
├── db/migration/
│   ├── V1__create_enums.sql               ← 9 enum
│   ├── V2__create_tables.sql              ← Tüm tablolar + unique constraint'ler
│   ├── V3__create_outbox_events.sql       ← outbox_events
│   └── V4__seed_data.sql                  ← 15 tag, 12 debate, 35 participant, 35 vote, 4 outcome
└── templates/                             ← Monolith artifact (silinmeli)
    ├── activate_account.html
    ├── email_change.html
    └── password_change.html
```

---

## 3. Teknolojiler

| Teknoloji | Kullanım |
|-----------|----------|
| Spring Boot 4.0.5 | Framework |
| PostgreSQL 17 | Primary DB (debate_db) |
| MongoDB 7.0 | Document read store |
| Redis 7 | Cache + presence + pub/sub |
| Flyway | DB Migration |
| MapStruct 1.6.3 | DTO ↔ Entity mapping |
| Kafka 7.6.1 | Event consumer (user.events) |
| Testcontainers 1.20.4 | Integration testleri |

---

## 4. Servis İçeriği Hakkında Özet

Debate-service; tartışma CRUD, participant yönetimi, oylama, argument, chat, reaction ve presence işlemlerini yönetir. PG-First (transactional) ve Mongo-First (document) olmak üzere iki yazma pattern'i kullanır. Outbox pattern ile PG yazmalarını MongoDB ve Redis'e senkronize eder. Kafka consumer (`UserEventConsumer`) ile user-service'ten gelen event'leri dinleyip MongoDB ve Redis'i sync eder.

### Data Flow Pattern'leri

| Pattern | Akış | Kullanım |
|---------|------|----------|
| **PG-First** | Write → PG + OutboxEvent → @TransactionalEventListener → MongoDB + Redis | Debate, Participant, Vote |
| **Mongo-First** | Write → MongoDB direkt | Argument, Chat, Reaction |
| **Read** | GET → Redis → miss → MongoDB aggregation | Tüm read endpoint'leri |
| **Kafka Consume** | user.events → UserEventConsumer → UserProfileSyncService → MongoDB + Redis | User sync |

### API Endpoints

| Method | Path | Açıklama |
|--------|------|----------|
| POST | `/debate` | Tartışma oluştur |
| PUT | `/debate/{id}` | Güncelle |
| PATCH | `/debate/{id}` | Kısmi güncelle |
| DELETE | `/debate/{id}` | Soft-delete |
| GET | `/debates` | Liste (sayfalanmış, filtrelenmiş) |
| GET | `/debates/{id}` | Detay |
| GET | `/debates/live` | Canlı tartışmalar (Redis) |
| POST | `/debates/{id}/start` | Başlat |
| POST | `/debates/{id}/end` | Bitir |
| POST | `/debates/{id}/cancel` | İptal et |
| POST | `/debates/{id}/join` | Katıl |
| POST | `/debates/{id}/invite` | Davet et |
| POST | `/debates/{id}/accept` | Daveti kabul et |
| POST | `/debates/{id}/approve/{userId}` | Katılımı onayla |
| POST | `/debates/{id}/decline` | Reddet |
| POST | `/debates/{id}/leave` | Ayrıl |
| DELETE | `/debates/{id}/kick/{userId}` | At |
| POST | `/debates/{id}/moderator/{userId}` | Moderator ata |
| DELETE | `/debates/{id}/moderator/{userId}` | Moderator kaldır |
| POST | `/debates/{id}/vote` | Oy ver |
| POST | `/debates/{id}/argument` | Argument ekle |
| PUT | `/debates/{id}/argument/{argId}` | Argument güncelle |
| POST | `/debates/{id}/argument/{argId}/react` | Reaction ekle |
| POST | `/debates/{id}/chat` | Mesaj gönder |
| PUT | `/debates/{id}/chat/{msgId}` | Mesaj düzenle |
| DELETE | `/debates/{id}/chat/{msgId}` | Mesaj sil |
| PATCH | `/debates/{id}/side/{userId}` | Taraf değiştir |
| GET | `/debates/{id}/participants` | Participant listesi |
| GET | `/debates/{id}/participants/live` | Canlı participant'lar (Redis) |
| GET | `/debates/{id}/arguments` | Argument listesi |
| GET | `/debates/{id}/chat` | Chat mesajları |
| GET | `/debates/{id}/votes` | Oy sayıları |
| POST | `/presence/heartbeat` | Heartbeat |
| GET | `/presence/online` | Online kullanıcılar |

### MongoDB Documents

| Document | Upsert Key | Açıklama |
|----------|------------|----------|
| DebateSessionDocument | `debateId` | Tartışma session projeksiyonu |
| DebateParticipantDocument | `session.debateId` | Participant + event listesi |
| DebateChatDocument | `debateId` | Chat mesajları |
| DebateActionDocument | `debateId` | Argument + reaction |
| UserProfileDocument | `userId` | Kafka consumer upsert |

### Redis Key Yapısı

| Key Pattern | Type | TTL |
|-------------|------|-----|
| `debate:live:{id}` | Hash | 2h |
| `debate:live:ids` | Set | 2h |
| `debate:votes:{id}` | Hash | 2h |
| `debate:participant:{id}:{userId}` | Hash | 2h |
| `debate:participants:{id}` | Set | 2h |
| `user:profile:{userId}` | Hash | 2h |
| `presence:user:{userId}` | Hash | 60s |
| `presence:online` | Set | 60s |

### Outbox Pattern

```
CoreService.save() + OutboxHelper.publishAndSave() — same @Transactional
    → @TransactionalEventListener(AFTER_COMMIT) + @Async → Listener → MongoDB/Redis
    → OutboxProcessor (@Scheduled 30s) — fallback for missed events
```

### Deleted User Handling

| Katman | Soft Delete | Hard Delete |
|--------|-------------|-------------|
| PG | DOKUNMA | DOKUNMA |
| MongoDB user_profiles | `deleted=true`, `[Deleted User]` | Document sil |
| MongoDB (tüm UserEmbed'ler) | `[Deleted User]` | `[Deleted User]` |
| Redis user:profile | Invalidate | Invalidate |

### Enums

| Enum | Değerler |
|------|----------|
| ParticipantSide | FOR, AGAINST, OBSERVER |
| ParticipantRole | CREATOR, PARTICIPANT, MODERATOR |
| ParticipantStatus | INVITED, JOIN_REQUESTED, ACCEPTED, DECLINED, KICKED, LEFT |
| DebateStatus | DRAFT, SCHEDULED, LIVE, COMPLETED, CANCELLED |
| DebateFormat | ONE_VS_ONE, TEAM, FREE_FOR_ALL, PANEL |
| DebateVisibility | PUBLIC, INVITE_ONLY |

---

## 5. Uygulanması Planlanan Kısımlar

| Özellik | Açıklama |
|---------|----------|
| Redis Lazy Cache | `UserProfileCacheService.getOrLoad(userId)` → Redis → miss → MongoDB → cache write |
| Redis presence:online cleanup | Stale entry temizleme (`goOffline()` hiç çağrılmıyor) |
| RateLimitService wiring | `isAllowed()` hiçbir filter/interceptor'dan çağrılmıyor |
| WebSocket (STOMP) | Real-time tartışma iletişimi (Redis pub/sub altyapısı hazır) |
| Bootstrap sync | Mevcut user'lar için MongoDB `user_profiles` batch populate |

---

## 6. Test Özeti ve Eksik Kısımlar

Test yok. redis-infra branch'inde 33 test dosyası vardı, microservice geçişinde kayboldu. Referans: `git show d7e9e46:<monolith-path>` ile erişilebilir.

### Unit Test Planı

| Sınıf | Kapsam |
|-------|--------|
| DebateServiceTest | CRUD, access control, status transitions |
| ParticipantServiceTest | join/invite/accept/approve/decline/leave/kick, side validation |
| VoteServiceTest | cast vote, OBSERVER-only kuralı, double vote prevention |
| ArgumentServiceTest | add/update, Mongo-First, UserEmbed |
| ChatServiceTest | send/edit/delete, Mongo-First |
| ReactionServiceTest | add, duplicate prevention (elemMatch) |
| DebateCacheServiceTest | cache read/write/invalidate |
| UserProfileCacheServiceTest | getOrLoad (lazy cache), invalidate |
| PresenceServiceTest | heartbeat, online tracking, stale cleanup |
| UserProfileSyncServiceTest | 5 event type, MongoDB upsert, Redis invalidate, anonimleştirme |
| OutboxHelperTest / OutboxProcessorTest | event publishing, fallback |

### Integration Test Planı

| Sınıf | Kapsam | Container |
|-------|--------|-----------|
| DebateControllerIT | CRUD, lifecycle, access control | PG + MongoDB + Redis |
| DebateParticipantControllerIT | join/invite/accept/leave/kick | PG + MongoDB + Redis |
| DebateVoteControllerIT | cast vote, counts, double vote | PG + MongoDB + Redis |
| DebateChatControllerIT | send/edit/delete | MongoDB |
| DebateActionControllerIT | arguments + reactions | MongoDB |
| PresenceControllerIT | heartbeat, online users | Redis |
| UserEventConsumerIT | Kafka event → MongoDB + Redis sync | PG + MongoDB + Redis + Kafka |

---

## 7. Güncel Sorunlar ve Buglar

| # | Sorun | Öncelik |
|---|-------|---------|
| 1 | `RedisProperties` prefix uyumsuzluğu — `@ConfigurationProperties(prefix="application.redis")` YAML'deki `redis:` ile eşleşmiyor, config sessizce ignore ediliyor | HIGH |
| 2 | `UserProfileCacheService` write-only — `getProfile()` / `getOrLoad()` yok, cache'e yazılıp hiç okunmuyor | HIGH |
| 3 | `presence:online` Set sürekli büyüyor — `goOffline()` hiç çağrılmıyor, stale entry'ler birikiyor | HIGH |
| 4 | `DebateService.create()` tek transaction'da 2 outbox event fırlatıyor — event'ler birleştirilmeli | MEDIUM |
| 5 | `RedisDebateCacheListener.cacheProfileIfMissing()` eksik veri yazıyor — `avatarUrl` her zaman null | MEDIUM |
| 6 | `RedisConfig` JSON serializer ile `incrementVote()` raw Long uyumsuzluğu — kırılgan | MEDIUM |
| 7 | `DebateCacheService.warmUp()` hiç çağrılmıyor — restart sonrası live debate cache boş | MEDIUM |
| 7 | Redis pub/sub mesajları publish ediliyor ama `MessageListener` yok — dead code | LOW |
| 8 | `RateLimitService` bean var ama hiçbir filter/interceptor'a wired değil | LOW |
| 9 | `templates/` dizininde user-service'e ait email şablonları duruyor (monolith artifact) | LOW |
