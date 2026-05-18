# AGENTS.md — debate-service

> Port: 8088 | Package: `com.founder.debateapp` | DB: PostgreSQL (`debate_db`) + MongoDB + Redis
> Kafka: **Producer + Consumer** — `user.events` topic (consumer), `debate.events` topic (producer + consumer), `DefaultErrorHandler` (3 retry → DLT)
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
│       └── EventType.java                 ← 24 değer, her biri kendi Class<?> eventClass field'ı
│   ├── event/
│   │   ├── kafka/                             ← 5 Kafka consumer event record (inbound)
│   │   │   ├── UserCreatedEvent.java          ← enabled alanı içerir
│   │   │   ├── UserUpdatedEvent.java          ← enabled alanı içerir
│   │   │   ├── ProfileUpdatedEvent.java
│   │   │   ├── UserSoftDeletedEvent.java
│   │   │   └── UserDeletedEvent.java
│   │   └── sync/                              ← 24 internal outbox event record
├── exception/
│   ├── error/debate/                      ← 19 domain exception
│   └── handler/
│       ├── BusinessErrorCodes.java        ← 400-416 arası debate error code'ları
│       ├── DebateExceptionHandler.java    ← @Order(1) domain handler
│       ├── GlobalExceptionHandler.java    ← @Order() catch-all
│       └── ExceptionResponse.java
├── kafka/
│   ├── TopicConfig.java                      ← NewTopic bean (debate.events, 3 partitions)
│   ├── outbox/
│   │   ├── OutboxHelper.java              ← Event publish + outbox save
│   │   └── OutboxProcessor.java           ← @Scheduled(2s) fallback processor
│   └── consumer/
│       ├── UserEventConsumer.java         ← @KafkaListener (user.events, groupId: debate-service-group)
│       ├── DebateMongoConsumer.java       ← @KafkaListener (debate.events, groupId: debate-mongo-sync) → MongoDB
│       ├── DebateCacheConsumer.java       ← @KafkaListener (debate.events, groupId: debate-redis-sync) → Redis
│       └── ReactionFlushConsumer.java     ← @KafkaListener (debate.events, groupId: debate-reaction-sync) → reaction final flush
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
    │   ├── RedisHelper.java               ← Ortak utility (toStringMap, toLong, safeGet)
    │   ├── DebateCacheService.java        ← Live debate cache
    │   ├── ReactionCacheService.java      ← Redis-first reaction write + grouped counts read
    │   ├── UserProfileCacheService.java   ← Lazy user profile cache (getOrLoad)
    │   ├── PresenceService.java           ← Heartbeat + online tracking
    │   └── cache/                         ← Cache DTO'lar (@Builder)
    │       ├── CachedLiveDebate.java
    │       ├── CachedParticipant.java
    │       └── CachedUserProfile.java
    └── sync/
        ├── reaction/
        │   ├── PendingReaction.java       ← Flush queue DTO (record: operation, argumentId, userId, type, createdAt)
        │   └── ReactionSyncProcessor.java ← @Scheduled(5s) flush, break-on-failure, per-debate ReentrantLock, idempotent ADD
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
| Kafka 7.6.1 | Producer + Consumer (user.events, debate.events), DefaultErrorHandler + DLT |
| Testcontainers 1.20.4 | Integration testleri |

---

## 4. Servis İçeriği Hakkında Özet

Debate-service; tartışma CRUD, participant yönetimi, oylama, argument, chat, reaction ve presence işlemlerini yönetir. PG-First (transactional), Mongo-First (document) ve Redis-First (reaction) olmak üzere üç yazma pattern'i kullanır. Outbox pattern ile PG yazmalarını MongoDB ve Redis'e senkronize eder. Kafka consumer (`UserEventConsumer`) ile user-service'ten gelen event'leri dinleyip MongoDB ve Redis'i sync eder.

### Data Flow Pattern'leri

| Pattern | Akış | Kullanım |
|---------|------|----------|
| **PG-First** | Write → PG + OutboxEvent → OutboxProcessor (@Scheduled 2s) → Kafka (debate.events) → Consumer (MongoDB/Redis) | Debate, Participant, Vote |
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
CoreService.save() + OutboxHelper.saveOutbox() — same @Transactional
    → Debezium CDC (PostgreSQL logical replication) → Kafka Connect → Kafka "debate.events" topic
    → 3 consumer groups: debate-mongo-sync (MongoDB), debate-redis-sync (Redis), debate-reaction-sync (reaction flush)
    → OutboxCleanupScheduler: periodically deletes processed outbox events older than 7 days
```

### Reaction Sync Pattern

```
LIVE debate:
    addReaction/updateReaction/deleteReaction → ReactionCacheService → Redis (counts + pending queue)
    ReactionSyncProcessor @Scheduled(5s) → flush pending → ReactionService (MongoDB)
    Break-on-failure: sadece başarılı item'lar kuyruktan kaldırılır
    Per-debate ReentrantLock: scheduled flush tryLock() (non-blocking), finalFlush lock() (blocking)
    Idempotent ADD: DuplicateKeyException catch → ignore

COMPLETED/CANCELLED:
    ReactionFlushConsumer (Kafka consumer) → finalFlush() → doFlush (lock) → delete Redis keys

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

DebateInternal (debate.events):
    All consumer groups share DefaultErrorHandler from KafkaConfig
    3 retry (FixedBackOff 2s interval) → DLT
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
| WebSocket (STOMP) | Real-time tartışma iletişimi — Phase 8, `feature/websocket` branch'inde geliştirilecek |
| Redis presence:online cleanup | Stale entry temizleme — WS faz'ında Sorted Set refactor ile çözülecek |
| Bootstrap sync | Mevcut user'lar için MongoDB `user_profiles` batch populate |

---

## 6. Test Özeti

40 test dosyası mevcut (26 unit + 13 integration/Kafka IT + 8 config), ~300+ @Test.

### Unit Tests (26)

| Sınıf | Kapsam |
|-------|--------|
| DebateServiceTest | CRUD, access control, status transitions |
| DebateServiceHelperTest | PG validation (ownership, status, capacity) |
| ParticipantServiceTest | join/invite/accept/approve/decline/leave/kick, side validation |
| VoteServiceTest | cast vote, OBSERVER-only kuralı, double vote prevention |
| ArgumentServiceTest | add/update/delete, Mongo-First, reaction counts (LIVE→Redis, COMPLETED→MongoDB) |
| ChatServiceTest | send/edit/delete, Mongo-First |
| ReactionServiceTest | MongoDB read-only + flush ops (save, updateType, delete) |
| ReactionCacheServiceTest | Redis-first add/update/delete, grouped counts, pending queue |
| ReactionSyncProcessorTest | scheduled flush, final flush, break-on-failure, per-debate lock, idempotent ADD |
| DebateLiveCacheServiceTest | live debate cache read/write/invalidate |
| DebateParticipantCacheServiceTest | participant cache read/write/invalidate |
| DebateVoteCacheServiceTest | vote cache read/write/invalidate |
| DebateQueryServiceTest | read orchestration (Redis → MongoDB) |
| OutboxHelperTest | event publishing |
| DebateMongoConsumerTest | debate lifecycle + participant events → MongoDB sync via Kafka |
| DebateCacheConsumerTest | debate/participant → Redis cache via Kafka |
| UserEventConsumerTest | 5 user event type → sync |
| ReactionFlushConsumerTest | COMPLETED/CANCELLED → final flush |
| DebateDocumentHelperTest | Mongo validation helper |
| ParticipantDocumentServiceTest | Participant document sorguları |
| MongoUserProfileRepositoryTest | EmbedTarget propagation (5 collection), markDeleted |
| UserProfileSyncServiceTest | 5 event type, MongoDB upsert, Redis invalidate, anonimleştirme |
| UserProfileCacheServiceTest | getOrLoad (lazy cache), invalidate |
| PresenceServiceTest | heartbeat, online tracking, stale cleanup |
| CacheMapperTest | DTO ↔ Cache mapping |

### Integration Tests (13)

| Sınıf | Kapsam | Container |
|-------|--------|-----------|
| DebateControllerIT | CRUD, lifecycle, access control | PG + MongoDB + Redis |
| DebateParticipantControllerIT | join/invite/accept/leave/kick | PG + MongoDB + Redis |
| DebateVoteControllerIT | cast vote, counts, double vote | PG + MongoDB + Redis |
| DebateChatControllerIT | send/edit/delete | MongoDB |
| DebateActionControllerIT | arguments + reactions (Redis-first) | MongoDB + Redis |
| DebateSessionControllerIT | session queries | PG + MongoDB + Redis |
| PresenceControllerIT | heartbeat, online users | Redis |
| UserEventConsumerIT | user.events → MongoDB + Redis sync | PG + MongoDB + Redis + Kafka |
| ReactionFlushConsumerIT | debate lifecycle → reaction final flush | PG + MongoDB + Redis + Kafka |
| OutboxKafkaIT | ~~kaldırıldı (Debezium CDC ile test edilemiyor)~~ | - | - |
| DebateMongoConsumerIT | debate.events → MongoDB sync | PG + MongoDB + Kafka |
| DebateCacheConsumerIT | debate.events → Redis cache sync | PG + Redis + Kafka |

### Test Config (8)

| Sınıf | Amaç |
|-------|------|
| BaseIT | Ortak integration test altyapısı (NoOp KafkaTemplate import) |
| PostgresTestContainer | PostgreSQL Testcontainers |
| MongoTestContainer | MongoDB Testcontainers |
| RedisTestContainer | Redis Testcontainers |
| KafkaTestContainer | Kafka Testcontainers |
| KafkaBaseIT | Kafka IT base class |
| RealKafkaConfig | Gerçek Kafka producer config (Kafka IT'ler için) |
| TestKafkaConfig | NoOp KafkaTemplate (Kafka IT'siz ortamda producer bean sağlar) |

---

## 7. Güncel Sorunlar ve Buglar

### Çözülen (Phase 7.5 — Production Readiness)

| # | Sorun | Çözüm |
|---|-------|-------|
| 1 | `pushPending` exception yutuyor → reaction veri kaybı | pushPending artık Redis state değişikliğinden ÖNCE çağrılıyor, exception durumunda Redis dokunulmuyor |
| 2 | MongoDB `user.userId` standalone index yok | `@CompoundIndex(name="idx_userId", def="{'user.userId': 1}")` eklendi (message, argument, reaction) |
| 3 | `presence:online` Set TTL yok, büyür | heartbeat'ta `expire(ONLINE_KEY, ttlSeconds*2)` eklendi |
| 4 | Kafka consumer `concurrency` tanımlı değil | `concurrency = "3"` tüm 4 listener'a eklendi |
| 5 | HikariCP pool sizing yok | debate-service: max=20, min=5; user-service: max=10, min=3 |
| 6 | ReactionSyncProcessor lock memory leak | `locks.keySet().retainAll(liveIds)` ile non-live debate lock'ları temizleniyor |
| 7 | PresenceService cleanup N individual hasKey | Batch `remove(ONLINE_KEY, staleIds.toArray())` ile tek çağrı |
| 8 | Debate.tags EAGER fetch | `FetchType.LAZY` olarak değiştirildi |
| 9 | resolveTags() N+1 query | `findByNameIgnoreCaseIn()` batch query + sadece yeni tag'ler save ediliyor |
| 10 | MongoDB title search regex | `Criteria.orOperator(title + description)` ile iyileştirildi (text index çalışmadı — Discovery #20) |
| 11 | Kafka replication factor hardcoded 1 | `${KAFKA_REPLICATION_FACTOR:1}` env ile parametric |
| 12 | `debate.events.DLT` topic bean yok | DLT topic bean'leri eklendi (her iki servis) |
| 13 | RedisProperties `@Configuration` anti-pattern | `@Configuration` kaldırıldı, `@EnableConfigurationProperties` ile register edildi |
| 14 | MongoDB connection pool config yok | `maxSize=50, minSize=5` (configurable via `@Value`) |
| 15 | Redis Lettuce connection pool config yok | `max-active: 16, max-idle: 8, min-idle: 2` |
| 16 | KafkaConfig `@ConditionalOnBean` eksik | `@ConditionalOnBean(KafkaOperations.class)` eklendi |

### Bilinen Race Conditions (WS fazında çözülecek)

| # | Sorun | Öncelik | Dosya |
|---|-------|---------|-------|
| RC-1 | `addReaction` non-atomic check-then-act — concurrent duplicate reaction | HIGH | `ReactionCacheService.java:43` |
| RC-5 | `resolveTags()` concurrent duplicate tag → 500 error | HIGH | `DebateService.java:216` |
| RC-8 | `Debate` entity'de `@Version` yok — status transition race | HIGH | `Debate.java` |
| RC-9 | `castVote` concurrent double vote → 500 error | MEDIUM | `VoteService.java:31` |
| RC-10 | `join` capacity check atomik değil — over-capacity olabilir | MEDIUM | `ParticipantService.java:32` |
| RC-11 | Concurrent join same user → 500 error | MEDIUM | `ParticipantService.java:32` |

### Bilinen Performans Sorunları (WS fazında çözülecek)

| # | Sorun | Öncelik | Dosya |
|---|-------|---------|-------|
| PF-1 | Debate list page N+1 participant count | HIGH | `DebateQueryService.java:50` |
| PF-2 | addReaction 8+ non-pipelined Redis komutu | HIGH | `ReactionCacheService.java:37-66` |
| PF-3 | ReactionSyncProcessor per-item resolveUserEmbed | HIGH | `ReactionSyncProcessor.java:110` |
| PF-4 | ReactionSyncProcessor per-item MongoDB write | HIGH | `ReactionSyncProcessor.java:75-99` |
| PF-5 | Heartbeat 6 non-pipelined Redis komutu | HIGH | `PresenceService.java:31-39` |
| PF-6 | getOrLoadBatch N Redis + N MongoDB individual query | HIGH | `UserProfileCacheService.java:87` |
| PF-7 | MongoDB regex search COLLSCAN (bilinen kısıtlama) | HIGH | `DebateSessionMongoRepository.java:46` |

### P3 — Gelecek

| # | Sorun | Öncelik | Dosya |
|---|-------|---------|-------|
| 17 | Bootstrap sync mekanizması yok — mevcut user'lar MongoDB'de yoksa orphan kalır | LOW | - |
| 18 | `UserProfileCacheService.getOrLoad()` — miss durumunda MongoDB + Redis round-trip | LOW | `UserProfileCacheService.java` |
