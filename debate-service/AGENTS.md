# AGENTS.md — debate-service

> Port: 8088 | Package: `com.founder.debateapp` | DB: PostgreSQL (`debate_db`) + MongoDB + Redis
> Kafka: **Consumer only** — `user.events` topic, `DefaultErrorHandler` (3 retry → DLT)
> **NO JwtService** — sadece HeaderAuthFilter

---

## 1. Kurallar

- **HeaderAuthFilter only** — JwtService yok. X-Gateway-Secret doğrula, X-User-* oku
- `UserPrincipal` — `record(Integer id, String email, Collection authorities)`
- `currentUser.id()` → Integer userId (tüm servislerde bu kullanılır)
- **Cross-service FK YASAK** — tüm user referansları plain `Integer`
- **MongoTemplate** only, `MongoRepository` extend yok, sadece aggregation pipeline
- **MongoDB stream/filter YASAK** — Document liste alanlarına karşı Java stream/filter/anyMatch yok. MongoTemplate `exists()`, aggregation veya `elemMatch` kullan
- **Redis:** Manuel cache, `@Cacheable` yok, asla source of truth değil (istisna: Reaction'lar LIVE debate'lerde Redis-first source of truth, COMPLETED'de MongoDB)
- **UserEmbed enrichment:** Listener'lar MongoDB'den `UserProfileDocument` okuyarak user isimlerini doldurur
- **SyncErrorHandler:** Outbox listener'ları (DebateSession, Participant, DebateCache) için merkezi `syncErrorHandler.handle()` — Kafka listener'ları `DefaultErrorHandler` kullanır (ayrı mekanizma)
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
│   ├── BeanConfig.java                    ← ObjectMapper bean
│   ├── KafkaConfig.java                   ← DefaultErrorHandler + DLT (FixedBackOff 2s × 3)
│   ├── MongoConfig.java                   ← MongoDB ayarları
│   ├── RedisConfig.java                   ← Redis ayarları
│   └── RedisProperties.java               ← Redis TTL config
├── controller/
│   ├── debate/
│   │   ├── DebateController.java          ← CRUD, lifecycle (start/end/cancel)
│   │   ├── DebateParticipantController.java ← Join/invite/accept/leave/kick/moderator
│   │   ├── DebateVoteController.java      ← Vote cast, vote counts
│   │   ├── DebateActionController.java    ← Argument CRUD + reactions (add/update/delete)
│   │   ├── DebateChatController.java      ← Chat send/edit/delete
│   │   └── DebateSessionController.java   ← Live session queries
│   └── presence/
│       └── PresenceController.java        ← Heartbeat + online users
├── document/
│   ├── debate/
│   │   ├── DebateSessionDocument.java     ← Tartışma session (debateId unique)
│   │   ├── DebateParticipantDocument.java ← Participant + event listesi
│   │   ├── DebateMessageDocument.java     ← Tekil chat mesajı (collection: debate_messages)
│   │   ├── DebateArgumentDocument.java    ← Tekil argument (collection: debate_arguments)
│   │   ├── DebateReactionDocument.java    ← Tekil reaction (collection: debate_reactions)
│   │   ├── ReactionType.java              ← LIKE, DISLIKE, INSIGHTFUL, vb.
│   │   └── embed/
│   │       ├── ArgumentItem.java          ← Argument embed
│   │       ├── MessageItem.java           ← Chat mesaj embed
│   │       ├── ParticipantItem.java       ← Participant embed
│   │       ├── ReactionItem.java          ← Reaction embed
│   │       ├── SessionEmbed.java          ← Session özet embed
│   │       └── UserEmbed.java             ← User projeksiyonu
│   └── user/
│       └── UserProfileDocument.java       ← Kafka consumer upsert (userId unique)
├── dto/
│   ├── request/
│   │   ├── debate/                        ← 11 request record (Validation annotations)
│   │   └── presence/                      ← HeartbeatRequest
│   └── response/debate/                   ← 10 response record (@Builder)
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
│       ├── EventType.java                 ← 24 değer, her biri kendi Class<?> eventClass field'ı
│       └── AggregateType.java             ← DEBATE, PARTICIPANT, VOTE, OUTCOME
├── event/
│   ├── kafka/                             ← 5 Kafka consumer event record
│   │   ├── UserCreatedEvent.java          ← enabled alanı içerir
│   │   ├── UserUpdatedEvent.java          ← enabled alanı içerir
│   │   ├── ProfileUpdatedEvent.java
│   │   ├── UserSoftDeletedEvent.java
│   │   └── UserDeletedEvent.java
│   └── sync/                              ← 24 internal outbox event record
├── exception/
│   ├── error/debate/                      ← 19 domain exception
│   └── handler/
│       ├── BusinessErrorCodes.java        ← 400-416 arası debate error code'ları
│       ├── DebateExceptionHandler.java    ← @Order(1) domain handler
│       ├── GlobalExceptionHandler.java    ← @Order() catch-all
│       └── ExceptionResponse.java
├── kafka/
│   └── UserEventConsumer.java             ← @KafkaListener + @KafkaHandler, ack-mode: record
├── mapper/
│   ├── DebateMapper.java                  ← Entity ↔ DTO
│   ├── CacheMapper.java                   ← Entity/Document ↔ Cache DTO
│   ├── DocumentMapper.java                ← Entity → Document, UserEmbed oluşturma, Kafka event → UserProfileDocument
│   └── EventMapper.java                   ← Entity → Event record
├── repository/
│   ├── debate/                            ← 5 JPA repository (Debate, Participant, Vote, Tag, Outcome)
│   ├── mongo/                             ← 6 MongoTemplate repository (extend yok)
│   │   ├── DebateArgumentMongoRepository.java    ← Argument queries, cursor-based pagination
│   │   ├── DebateMessageMongoRepository.java     ← Chat message queries, cursor-based pagination
│   │   ├── DebateReactionMongoRepository.java    ← Reaction queries, aggregation grouped counts
│   │   ├── DebateParticipantMongoRepository.java ← Participant queries
│   │   ├── DebateSessionMongoRepository.java     ← Session queries
│   │   └── MongoUserProfileRepository.java       ← UserProfile CRUD + upsert + EmbedTarget propagation (5 collection)
│   └── outbox/
│       └── OutboxEventRepository.java     ← Outbox event JPA
├── security/
│   ├── HeaderAuthFilter.java              ← X-Gateway-Secret doğrula
│   ├── UserPrincipal.java                 ← record(id, email, authorities)
│   └── SecurityConfig.java                ← HeaderAuthFilter config
└── service/
    ├── core/                              ← PG-First servisleri
    │   ├── debate/
    │   │   ├── DebateService.java         ← CRUD, lifecycle, outbox publish
    │   │   └── DebateServiceHelper.java   ← PG validation (ownership, status, capacity)
    │   ├── participant/ParticipantService.java ← Join/invite/accept/kick/leave/moderator
    │   └── vote/VoteService.java          ← Vote cast (OBSERVER-only)
    ├── document/                          ← Mongo-First + MongoDB read servisleri
    │   ├── ArgumentService.java           ← Argument CRUD (MongoDB direkt), reaction counts: LIVE→Redis, COMPLETED→MongoDB
    │   ├── ChatService.java               ← Chat CRUD (MongoDB direkt, DebateMessageMongoRepository)
    │   ├── ReactionService.java           ← MongoDB read-only + internal flush ops (save, updateType, delete)
    │   ├── DebateDocumentHelper.java      ← Mongo validation (requireLive, requireAcceptedParticipant, resolveUserEmbed)
    │   ├── ParticipantDocumentService.java ← Participant document sorguları
    │   └── SessionService.java            ← Session document sorguları
    ├── query/
    │   └── DebateQueryService.java        ← Read orchestration (Redis → MongoDB)
    ├── redis/
    │   ├── DebateCacheService.java        ← Live debate cache
    │   ├── ReactionCacheService.java      ← Redis-first reaction write + grouped counts read
    │   ├── UserProfileCacheService.java   ← Lazy user profile cache (getOrLoad)
    │   ├── PresenceService.java           ← Heartbeat + online tracking
    │   └── cache/                         ← Cache DTO'lar (@Builder)
    │       ├── CachedLiveDebate.java
    │       ├── CachedParticipant.java
    │       └── CachedUserProfile.java
    └── sync/
        ├── SyncErrorHandler.java          ← Merkezi hata yönetimi (outbox listener'ları)
        ├── debate/
        │   ├── DebateSessionListener.java ← Debate lifecycle → MongoDB
        │   ├── ParticipantListener.java   ← Participant events → MongoDB
        │   └── DebateCacheListener.java   ← Debate/participant → Redis cache
        ├── outbox/
        │   ├── OutboxHelper.java          ← Event publish + outbox save
        │   └── OutboxProcessor.java       ← @Scheduled(30s) fallback processor
        ├── reaction/
        │   ├── PendingReaction.java       ← Flush queue DTO (record: operation, argumentId, userId, type, createdAt)
        │   └── ReactionSyncProcessor.java ← @Scheduled(5s) flush, break-on-failure, age eviction (5m), idempotent ADD
        └── user/
            └── UserProfileSyncService.java ← Kafka event → MongoDB + Redis sync (EventMapper kullanır)

src/main/resources/
├── application.yml                        ← spring.application.name + config.import only
└── db/migration/
    ├── V1__create_enums.sql               ← 9 enum
    ├── V2__create_tables.sql              ← Tüm tablolar + unique constraint'ler
    ├── V3__create_outbox_events.sql       ← outbox_events
    └── V4__seed_data.sql                  ← 15 tag, 12 debate, 35 participant, 35 vote, 4 outcome
```

---

## 3. Teknolojiler

| Teknoloji | Kullanım |
|-----------|----------|
| Spring Boot 4.0.5 | Framework |
| PostgreSQL 17 | Primary DB (debate_db) |
| MongoDB 7.0 | Document read store |
| Redis 7 | Cache + presence + reaction-first-write |
| Flyway | DB Migration |
| MapStruct 1.6.3 | DTO ↔ Entity mapping |
| Kafka 7.6.1 | Event consumer (user.events), DefaultErrorHandler + DLT |
| Testcontainers 1.20.4 | Integration testleri |

---

## 4. Servis İçeriği Hakkında Özet

Debate-service; tartışma CRUD, participant yönetimi, oylama, argument, chat, reaction ve presence işlemlerini yönetir. PG-First (transactional), Mongo-First (document) ve Redis-First (reaction) olmak üzere üç yazma pattern'i kullanır. Outbox pattern ile PG yazmalarını MongoDB ve Redis'e senkronize eder. Kafka consumer (`UserEventConsumer`) ile user-service'ten gelen event'leri dinleyip MongoDB ve Redis'i sync eder.

### Data Flow Pattern'leri

| Pattern | Akış | Kullanım |
|---------|------|----------|
| **PG-First** | Write → PG + OutboxEvent → @TransactionalEventListener → MongoDB + Redis | Debate, Participant, Vote |
| **Mongo-First** | Write → MongoDB direkt | Argument, Chat |
| **Redis-First** | Write → Redis (LIVE) → scheduled flush → MongoDB | Reaction |
| **Read** | GET → Redis → miss → MongoDB aggregation | Tüm read endpoint'leri |
| **Kafka Consume** | user.events → UserEventConsumer (ack-mode: record) → UserProfileSyncService → MongoDB + Redis; DefaultErrorHandler: 3 retry (2s) → DLT (`user.events.DLT`) | User sync |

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
| DELETE | `/debates/{id}/argument/{argId}` | Argument sil |
| GET | `/debates/{id}/arguments` | Argument listesi (cursor-based pagination) |
| POST | `/debates/{id}/argument/{argId}/react` | Reaction ekle (Redis-first) |
| PUT | `/debates/{id}/argument/{argId}/react` | Reaction güncelle (Redis-first) |
| DELETE | `/debates/{id}/argument/{argId}/react` | Reaction sil (Redis-first) |
| GET | `/debates/{id}/argument/{argId}/reactions` | Reaction listesi (MongoDB) |
| POST | `/debates/{id}/chat` | Mesaj gönder |
| PUT | `/debates/{id}/chat/{msgId}` | Mesaj düzenle |
| DELETE | `/debates/{id}/chat/{msgId}` | Mesaj sil |
| GET | `/debates/{id}/chat` | Chat mesajları (cursor-based pagination) |
| PATCH | `/debates/{id}/side/{userId}` | Taraf değiştir |
| GET | `/debates/{id}/participants` | Participant listesi |
| GET | `/debates/{id}/participants/live` | Canlı participant'lar (Redis) |
| GET | `/debates/{id}/votes` | Oy sayıları |
| POST | `/presence/heartbeat` | Heartbeat |
| GET | `/presence/online` | Online kullanıcılar |

### MongoDB Documents

| Document | Upsert Key | Açıklama |
|----------|------------|----------|
| DebateSessionDocument | `debateId` | Tartışma session projeksiyonu |
| DebateParticipantDocument | `session.debateId` | Participant + event listesi |
| DebateMessageDocument | `session.debateId` + `messageId` (unique compound) | Tekil chat mesajı |
| DebateArgumentDocument | `session.debateId` + `argumentId` (UUID, unique compound) | Tekil argument |
| DebateReactionDocument | `session.debateId` + `argumentId` + `user.userId` (unique compound) | Tekil reaction |
| UserProfileDocument | `userId` | Kafka consumer upsert |

### Redis Key Yapısı

| Key Pattern | Type | TTL | Açıklama |
|-------------|------|-----|----------|
| `debate:live:{id}` | Hash | 2h | Live debate cache |
| `debate:live:ids` | Set | 2h | Cached live debate ID'leri |
| `debate:votes:{id}` | Hash | 2h | Vote sayıları |
| `debate:participant:{id}:{userId}` | Hash | 2h | Participant cache |
| `debate:participants:{id}` | Set | 2h | Participant ID set |
| `user:profile:{userId}` | Hash | 2h | User profile cache |
| `presence:user:{userId}` | Hash | 60s | Heartbeat tracking |
| `presence:online` | Set | 60s | Online user set |
| `debate:reactions:{id}` | Hash | 2h | Grouped reaction counts (field: {argId}:{type}) |
| `debate:reaction:user:{id}:{userId}` | Hash | 2h | Duplicate check (field: argId → type) |
| `debate:reaction:users:{id}` | Set | 2h | Cleanup index |
| `debate:reactions:pending:{id}` | List | 2h | MongoDB flush queue |

### Outbox Pattern

```
CoreService.save() + OutboxHelper.publishAndSave() — same @Transactional
    → @TransactionalEventListener(AFTER_COMMIT) + @Async → Listener → MongoDB/Redis
    → OutboxProcessor (@Scheduled 30s) — fallback for missed events
```

### Reaction Sync Pattern

```
LIVE debate:
    addReaction/updateReaction/deleteReaction → ReactionCacheService → Redis (counts + pending queue)
    ReactionSyncProcessor @Scheduled(5s) → flush pending → ReactionService (MongoDB)
    Break-on-failure: sadece başarılı item'lar kuyruktan kaldırılır
    Age eviction: 5 dakikayı geçen pending item'lar zorla işlenir
    Idempotent ADD: DuplicateKeyException catch → ignore

COMPLETED/CANCELLED:
    @TransactionalEventListener(DEBATE_COMPLETED/CANCELLED) → final flush → delete Redis keys

ArgumentService.getArguments():
    isDebateCached(debateId) → Redis (ReactionCacheService.getGroupedCounts)
    else → MongoDB (ReactionService.findReactionCountsByArgumentIds)
```

### Kafka Error Handling

```
UserEventConsumer (ack-mode: record):
    Başarılı → Spring auto-commit
    Exception → KafkaConfig.DefaultErrorHandler:
        3 retry (FixedBackOff 2s interval)
        Tüm retry'lar başarısız → DeadLetterPublishingRecoverer → user.events.DLT topic
```

### Deleted User Handling

| Katman | Soft Delete | Hard Delete |
|--------|-------------|-------------|
| PG | DOKUNMA | DOKUNMA |
| MongoDB user_profiles | `deleted=true`, `[Deleted User]`, tüm PII null (email, bio, education, profilePictureId, location, interestedTags) | Document sil |
| MongoDB (tüm UserEmbed'ler) | `anonymizeAllEmbeds()` → `[Deleted User]`, profilePictureId=null | `[Deleted User]` |
| Redis user:profile | Invalidate | Invalidate |

### MongoUserProfileRepository — EmbedTarget

5 collections'a user update propagation:
- `MESSAGE` → `debate_messages` (field: `user`, criteria: `user.userId`)
- `ARGUMENT` → `debate_arguments` (field: `user`, criteria: `user.userId`)
- `REACTION` → `debate_reactions` (field: `user`, criteria: `user.userId`)
- `SESSION` → `debate_sessions` (field: `creator`, criteria: `creator.userId`)
- `PARTICIPANT` → `debate_participants` (field: `participants.$.user`, criteria: `participants.user.userId`)

| Metot | Açıklama |
|-------|----------|
| `propagateUserUpdate()` | firstName, lastName, userName → tüm 5 collection |
| `propagateProfilePicture()` | profilePictureId → tüm 5 collection |
| `anonymizeAllEmbeds()` | `[Deleted User]` + profilePictureId=null → tüm 5 collection |
| `markDeleted()` | deleted=true + `[Deleted User]` + tüm PII null |

### Enums

| Enum | Değerler |
|------|----------|
| ParticipantSide | FOR, AGAINST, OBSERVER |
| ParticipantRole | CREATOR, PARTICIPANT, MODERATOR |
| ParticipantStatus | INVITED, JOIN_REQUESTED, ACCEPTED, DECLINED, KICKED, LEFT |
| DebateStatus | DRAFT, SCHEDULED, LIVE, COMPLETED, CANCELLED |
| DebateFormat | ONE_VS_ONE, TEAM, FREE_FOR_ALL, PANEL |
| DebateVisibility | PUBLIC, INVITE_ONLY |
| ReactionType | LIKE, DISLIKE, INSIGHTFUL, vb. |

---

## 5. Uygulanması Planlanan Kısımlar

| Özellik | Açıklama |
|---------|----------|
| Redis Lazy Cache | `UserProfileCacheService.getOrLoad(userId)` → Redis → miss → MongoDB → cache write |
| Redis presence:online cleanup | Stale entry temizleme (`goOffline()` hiç çağrılmıyor) |
| WebSocket (STOMP) | Real-time tartışma iletişimi — sync event'ler hook, response QueryService'ten üretilecek |
| Bootstrap sync | Mevcut user'lar için MongoDB `user_profiles` batch populate |

---

## 6. Test Özeti

32 test dosyası mevcut (22 unit + 5 integration + 5 config).

### Unit Tests (22)

| Sınıf | Kapsam |
|-------|--------|
| DebateServiceTest | CRUD, access control, status transitions |
| ParticipantServiceTest | join/invite/accept/approve/decline/leave/kick, side validation |
| VoteServiceTest | cast vote, OBSERVER-only kuralı, double vote prevention |
| ArgumentServiceTest | add/update/delete, Mongo-First, reaction counts (LIVE→Redis, COMPLETED→MongoDB) |
| ChatServiceTest | send/edit/delete, Mongo-First |
| ReactionServiceTest | MongoDB read-only + flush ops (save, updateType, delete) |
| ReactionCacheServiceTest | Redis-first add/update/delete, grouped counts, pending queue |
| ReactionSyncProcessorTest | scheduled flush, final flush, break-on-failure, age eviction, idempotent ADD |
| DebateCacheServiceTest | cache read/write/invalidate |
| UserProfileCacheServiceTest | getOrLoad (lazy cache), invalidate |
| PresenceServiceTest | heartbeat, online tracking, stale cleanup |
| UserProfileSyncServiceTest | 5 event type, MongoDB upsert, Redis invalidate, anonimleştirme |
| OutboxHelperTest | event publishing |
| OutboxProcessorTest | fallback processing |
| DebateQueryServiceTest | read orchestration (Redis → MongoDB) |
| DebateSessionListenerTest | debate lifecycle → MongoDB sync |
| ParticipantListenerTest | participant events → MongoDB sync |
| DebateCacheListenerTest | debate/participant → Redis cache |
| SyncErrorHandlerTest | error handling |
| MongoUserProfileRepositoryTest | EmbedTarget propagation (5 collection), markDeleted |
| CacheMapperTest | DTO ↔ Cache mapping |
| DebateDocumentHelperTest | Mongo validation helper |
| ParticipantDocumentServiceTest | Participant document sorguları |

### Integration Tests (5)

| Sınıf | Kapsam | Container |
|-------|--------|-----------|
| DebateControllerIT | CRUD, lifecycle, access control | PG + MongoDB + Redis |
| DebateParticipantControllerIT | join/invite/accept/leave/kick | PG + MongoDB + Redis |
| DebateVoteControllerIT | cast vote, counts, double vote | PG + MongoDB + Redis |
| DebateChatControllerIT | send/edit/delete | MongoDB |
| DebateActionControllerIT | arguments + reactions (Redis-first) | MongoDB + Redis |
| DebateSessionControllerIT | session queries | PG + MongoDB + Redis |
| PresenceControllerIT | heartbeat, online users | Redis |

### Test Config (5)

| Sınıf | Amaç |
|-------|------|
| BaseIT | Ortak integration test altyapısı (NoOp KafkaTemplate import) |
| PostgresTestContainer | PostgreSQL Testcontainers |
| MongoTestContainer | MongoDB Testcontainers |
| RedisTestContainer | Redis Testcontainers |
| TestKafkaConfig | NoOp KafkaTemplate (Kafka IT'siz ortamda producer bean sağlar) |

---

## 7. Güncel Sorunlar ve Buglar

| # | Sorun | Öncelik |
|---|-------|---------|
| 1 | `RedisProperties` prefix uyumsuzluğu — config sessizce ignore ediliyor | HIGH |
| 2 | `presence:online` Set sürekli büyüyor — `goOffline()` hiç çağrılmıyor, stale entry'ler birikiyor | HIGH |
| 3 | `DebateService.create()` tek transaction'da 2 outbox event fırlatıyor — event'ler birleştirilmeli | MEDIUM |
| 4 | `DebateCacheListener.cacheProfileIfMissing()` eksik veri yazıyor — `avatarUrl` her zaman null | MEDIUM |
| 5 | `RedisConfig` JSON serializer ile `incrementVote()` raw Long uyumsuzluğu — kırılgan | MEDIUM |
| 6 | `DebateCacheService.warmUp()` hiç çağrılmıyor — restart sonrası live debate cache boş | MEDIUM |
