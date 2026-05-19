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
- **Event enrichment:** Debebe consumer'lar MongoDB okumaz — gerekli tüm veri event payload'da taşınır
- **Cache bağımsızlığı:** Cache servisleri (DebateLive, Participant, Vote, Reaction, Presence) asla MongoDB'ye doğrudan erişmez. İstisna: `UserProfileCacheService` (MongoDB source of truth)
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
│   ├── request/debate/                    ← 11 request record (Validation annotations)
│   ├── request/presence/                  ← HeartbeatRequest
│   └── response/debate/                   ← 10 response record (@Builder)
├── entity/
│   ├── BaseEntity.java                    ← createdAt, updatedAt, deleted
│   ├── debate/
│   │   ├── Debate.java                    ← creatorId (Integer), status, format, visibility
│   │   ├── DebateParticipant.java         ← userId (Integer), side, role, status
│   │   ├── Vote.java                      ← voterId (Integer), side
│   │   ├── Tag.java                       ← name, usageCount
│   │   ├── DebateOutcome.java             ← debateId, winningSide, resultType, vote counts
│   │   └── enums/                         ← 9 enum (Status, Format, Visibility, Role, Side, etc.)
│   ├── outbox/
│   │   ├── OutboxEvent.java               ← Outbox event entity
│   │   └── EventType.java                 ← 24 değer, her biri kendi eventClass field'ı
│   └── event/                             ← 24 internal outbox event record + 5 Kafka inbound
├── exception/
│   ├── error/debate/                      ← 19 domain exception
│   └── handler/
│       ├── BusinessErrorCodes.java        ← 400-416 arası debate error code'ları
│       ├── DebateExceptionHandler.java    ← @Order(1) domain handler
│       ├── GlobalExceptionHandler.java    ← @Order() catch-all
│       └── ExceptionResponse.java
├── kafka/
│   ├── TopicConfig.java                   ← NewTopic bean (debate.events, 3 partitions)
│   ├── outbox/
│   │   └── OutboxHelper.java              ← Event publish + outbox save
│   └── consumer/
│       ├── UserEventConsumer.java         ← @KafkaListener (user.events, groupId: debate-service-group)
│       ├── DebateMongoConsumer.java       ← @KafkaListener (debate.events, groupId: debate-mongo-sync) → MongoDB
│       ├── DebateCacheConsumer.java       ← @KafkaListener (debate.events, groupId: debate-redis-sync) → Redis
│       └── ReactionFlushConsumer.java     ← @KafkaListener (debate.events, groupId: debate-reaction-sync) → reaction final flush
├── mapper/
│   ├── DebateMapper.java                  ← Entity ↔ DTO
│   ├── CacheMapper.java                   ← Event → Cache DTO (DebateStartedEvent/DebateUpdatedEvent → CachedLiveDebate)
│   ├── DocumentMapper.java                ← Entity/Document → DTO, UserEmbed oluşturma
│   └── EventMapper.java                   ← Entity → Event record
├── repository/
│   ├── debate/                            ← 5 JPA repository (Debate, Participant, Vote, Tag, Outcome)
│   ├── mongo/                             ← 6 MongoTemplate repository (extend yok)
│   └── outbox/
│       └── OutboxEventRepository.java     ← Outbox event JPA
├── security/
│   ├── HeaderAuthFilter.java              ← X-Gateway-Secret doğrula
│   ├── UserPrincipal.java                 ← record(id, email, authorities)
│   └── SecurityConfig.java                ← HeaderAuthFilter config
└── service/
    ├── core/                              ← PG-First servisleri
    │   ├── debate/DebateService.java       ← CRUD, lifecycle, outbox publish
    │   ├── debate/DebateServiceHelper.java ← PG validation (ownership, status, capacity)
    │   ├── participant/ParticipantService.java ← Join/invite/accept/kick/leave/moderator
    │   └── vote/VoteService.java          ← Vote cast (OBSERVER-only)
    ├── document/                          ← Mongo-First + MongoDB read servisleri
    │   ├── ArgumentService.java           ← Argument CRUD (MongoDB direkt)
    │   ├── ChatService.java               ← Chat CRUD (MongoDB direkt)
    │   ├── ReactionService.java           ← MongoDB read-only + internal flush ops
    │   ├── DebateDocumentHelper.java      ← Mongo validation + resolveUserEmbed
    │   ├── ParticipantDocumentService.java ← Participant document sorguları
    │   └── SessionService.java            ← Session document sorguları
    ├── query/
    │   └── DebateQueryService.java        ← Read orchestration (Redis → MongoDB)
    ├── redis/
    │   ├── RedisHelper.java               ← Ortak utility (toStringMap, toLong, safeGet)
    │   ├── DebateLiveCacheService.java    ← Live debate cache (Mongo-bağımsız, event→cache)
    │   ├── DebateParticipantCacheService.java ← Participant cache
    │   ├── DebateVoteCacheService.java    ← Vote cache
    │   ├── ReactionCacheService.java      ← Redis-first reaction write + grouped counts read
    │   ├── UserProfileCacheService.java   ← Lazy user profile cache (getOrLoad, MongoDB fallback)
    │   ├── PresenceService.java           ← Heartbeat + online tracking
    │   └── cache/                         ← Cache DTO'lar (@Builder)
    │       ├── CachedLiveDebate.java       ← id, title, status, format, visibility, tags, creatorId, createdAt
    │       ├── CachedParticipant.java      ← side, role, status
    │       └── CachedUserProfile.java      ← userId, username, firstName, lastName, profilePictureId
    └── sync/
        ├── reaction/
        │   ├── PendingReaction.java       ← Flush queue DTO
        │   └── ReactionSyncProcessor.java ← @Scheduled(5s) flush, break-on-failure, per-debate ReentrantLock
        └── user/
            └── UserProfileSyncService.java ← Kafka event → MongoDB + Redis sync

src/main/resources/
├── application.yml                        ← spring.application.name + config.import only
└── db/migration/
    ├── V1__create_enums.sql               ← 9 enum
    ├── V2__create_tables.sql              ← Tüm tablolar + unique constraint'ler + performans index'leri
    ├── V3__create_outbox_events.sql       ← outbox_events
    └── V4__seed_data.sql                  ← 15 tag, 12 debate, 35 participant, 35 vote, 4 outcome
```

---

## 3. Data Flow Pattern'leri

| Pattern | Akış | Kullanım |
|---------|------|----------|
| **PG-First** | Write → PG + OutboxEvent → Debezium CDC → Kafka → Consumer (MongoDB/Redis) | Debate, Participant, Vote |
| **Mongo-First** | Write → MongoDB direkt | Argument, Chat |
| **Redis-First** | Write → Redis (LIVE) → scheduled flush → MongoDB | Reaction |
| **Read** | GET → Redis → miss → MongoDB aggregation | Tüm read endpoint'leri |
| **Kafka Consume** | user.events → UserEventConsumer → UserProfileSyncService → MongoDB + Redis | User sync |

### Event → Redis Cache Flow (Phase 7.6 sonrası)

```
DebateService.start() → Enriched DebateStartedEvent (title, format, visibility, tags, creatorId, createdAt)
    → Debezium CDC → Kafka debate.events
    → DebateCacheConsumer.handleDebateStarted():
        CacheMapper.toCachedLiveDebate(event) → liveCacheService.cacheLiveDebate(cached)  ← Mongo OKUMASIZ
        participantCacheService.cacheParticipant(creatorId, OBSERVER, CREATOR, ACCEPTED)   ← creator participant cache

DebateService.update() → DebateUpdatedEvent → handleDebateUpdated():
    status == "LIVE" → cacheLiveDebate() (putAll upsert, self-heal)
    status != "LIVE" → skip
```

### CachedLiveDebate (Phase 7.6 sonrası)

| Alan | Redis Key | Açıklama |
|------|-----------|----------|
| `id` | `id` | debateId (String) |
| `title`, `status`, `format`, `visibility` | `title`, `status`, `format`, `visibility` | Metadata |
| `tags` | `tags` | Comma-separated string |
| `creatorId` | `creatorId` | Sadece ID (isimler yok — participant cache + UserProfileCacheService ile resolve) |
| `createdAt` | `createdAt` | ISO instant string |

---

## 4. API & Veri Yapıları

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
| PUT | `/debates/{id}/argument/{argId}/react` | Reaction güncelle |
| DELETE | `/debates/{id}/argument/{argId}/react` | Reaction sil |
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

| Document | Collection | Key | Indexes |
|----------|-----------|-----|---------|
| DebateSessionDocument | `debate_sessions` | `debateId` (unique) | `idx_status_visibility_createdAt`, `idx_creator_userId`, `idx_tags_status` |
| DebateParticipantDocument | `debate_participants` | `session.debateId` | — |
| DebateMessageDocument | `debate_messages` | `session.debateId` + `messageId` | `idx_userId`, `idx_debateId_messageId` |
| DebateArgumentDocument | `debate_arguments` | `session.debateId` + `argumentId` | `idx_userId`, `idx_debateId_argumentId` |
| DebateReactionDocument | `debate_reactions` | `session.debateId` + `argumentId` + `user.userId` | `idx_userId`, `idx_debateId_argId_userId` |
| UserProfileDocument | `user_profiles` | `userId` (unique) | — |

### Redis Key Yapısı

| Key Pattern | Type | TTL | Açıklama |
|-------------|------|-----|----------|
| `debate:live:{id}` | Hash | 2h | Live debate cache (creatorId only, no embed) |
| `debate:live:ids` | Set | 2h | Cached live debate ID'leri |
| `debate:votes:{id}` | Hash | 2h | Vote sayıları (FOR/AGAINST) |
| `debate:participant:{id}:{userId}` | Hash | 2h | Participant cache (side/role/status) |
| `debate:participants:{id}` | ZSet | 2h | Participant ID set (score: timestamp) |
| `user:profile:{userId}` | Hash | 2h | User profile cache |
| `presence:user:{userId}` | Hash | 60s | Heartbeat tracking |
| `presence:online` | Set | 60s | Online user set |
| `debate:reactions:{id}` | Hash | 2h | Grouped reaction counts (field: {argId}:{type}) |
| `debate:reaction:user:{id}:{userId}` | Hash | 2h | Duplicate check (field: argId → type) |
| `debate:reaction:users:{id}` | Set | 2h | Cleanup index |
| `debate:reactions:pending:{id}` | List | 2h | MongoDB flush queue |

### PG Indexes

| Tablo | Index | Tip |
|-------|-------|-----|
| `debates` | PK `debate_id` | Unique |
| `debates` | `uq_debates_creator_title` (creator_id, title) | — |
| `debate_participants` | PK `participant_id` | Unique |
| `debate_participants` | `uq_debate_user` (debate_id, user_id) | Unique |
| `debate_participants` | `idx_participants_debate_status` (debate_id, status) | Composite |
| `votes` | PK `vote_id` | Unique |
| `votes` | `uq_vote_per_user` (debate_id, voter_id) | Unique |
| `votes` | `idx_votes_debate_side` (debate_id, side) | Composite |
| `debate_outcomes` | PK `outcome_id` + `uq_outcome_debate` (debate_id) | Unique |
| `tags` | PK `tag_id` + `uq_tags_name` (name) | Unique |
| `outbox_events` | PK `id` + `idx_outbox_created` (created_at) | — |

---

## 5. Kafka & Event Patterns

### Outbox Pattern

```
CoreService.save() + OutboxHelper.saveOutbox() — same @Transactional
    → Debezium CDC (PostgreSQL logical replication) → Kafka Connect → Kafka "debate.events" topic
    → 3 consumer groups: debate-mongo-sync (MongoDB), debate-redis-sync (Redis), debate-reaction-sync (reaction flush)
```

### Reaction Sync Pattern

```
LIVE debate:
    addReaction/updateReaction/deleteReaction → ReactionCacheService → Redis (counts + pending queue)
    ReactionSyncProcessor @Scheduled(5s) → flush pending → ReactionService (MongoDB)
    Break-on-failure, per-debate ReentrantLock, idempotent ADD

COMPLETED/CANCELLED:
    ReactionFlushConsumer (Kafka consumer) → finalFlush() → doFlush (lock) → delete Redis keys
```

### Kafka Error Handling

Tüm consumer'lar `DefaultErrorHandler`: 3 retry (FixedBackOff 2s interval) → DLT

### Deleted User Handling

| Katman | Soft Delete | Hard Delete |
|--------|-------------|-------------|
| PG | DOKUNMA | DOKUNMA |
| MongoDB user_profiles | `deleted=true`, `[Deleted User]`, tüm PII null | Document sil |
| MongoDB (tüm UserEmbed'ler) | `anonymizeAllEmbeds()` → `[Deleted User]` | `[Deleted User]` |
| Redis user:profile | Invalidate | Invalidate |

---

## 6. Test & Fazlar

| Faz | İçerik | Durum |
|-----|--------|-------|
| Phase 2 — Debate Core | CRUD, participant, vote, outbox, MongoDB, Redis | ✅ |
| Phase 5.5 — Document Normalization | Wrapper docs → ayrı collections | ✅ |
| Phase 5.6 — Redis-First Reactions | Reaction cache → MongoDB flush | ✅ |
| Phase 5.8 — Debezium CDC | OutboxProcessor kaldırıldı | ✅ |
| Phase 7.5 — Production Readiness | P0-P2 fixes, connection pools, lock leak | ✅ |
| Phase 7.6 — Event Enrichment | Debate event zenginleştirme, Mongo-bağımsız Redis consumer | ✅ |
| Phase 7.7 — EAGER→LAZY & PG Index | OneToOne LAZY, composite index'ler | ✅ |
| Phase 7.8 — Perf: N+1 & Pipeline | Participant count batch, Redis pipeline | 🔴 Devam ediyor |
| Phase 8 — WebSocket | STOMP tabanlı real-time iletişim | Planlandı |

---

## 7. Güncel Sorunlar

### Çözülen (Phase 7.6 — 7.8)

| # | Sorun | Çözüm |
|---|-------|-------|
| 1 | DebateStartedEvent Redis race condition (mongo-sync vs redis-sync) | Event enrichment — Redis consumer artık MongoDB okumuyor |
| 2 | CachedLiveDebate'de creator tekrarı | Creator kaldırıldı → creatorId, participant cache + UserProfileCacheService ile resolve |
| 3 | DebateLiveCacheService Mongo bağımlılığı | SessionService kaldırıldı, her şey event→cache |
| 4 | CacheMapper document→cache dönüşümleri | Kaldırıldı, sadece event→cache (UserProfile hariç) |
| 5 | User.profile + UserProfile.user + Debate.outcome EAGER fetch | `FetchType.LAZY` eklendi |
| 6 | PG index eksiklikleri | `debate_participants(debate_id,status)`, `votes(debate_id,side)`, `tokens(user_id,status/status,expires/status,created)` |
| 7 | N+1 participant count per-item MongoDB aggregation | Batch `$in + $group` aggregation tek sorguda |
| 8 | PresenceService heartbeat 6 non-pipelined Redis komutu | 3x `put()` → 1x `putAll()` (6→4 round trips) |
| 9 | ReactionCacheService.getGroupedCounts tüm hash taraması | `multiGet()` ile sadece istenen field'lar |
| 10 | ReactionCacheService.deleteReactionKeys N+3 ayrı delete | Batch `delete(keys)` tek komutta |
| 11 | ReactionCacheService Mongo bağımlılığı (resolveUserEmbed) | Kaldırıldı, response sadece userId dönüyor |
| 12 | MongoDB debate_sessions gereksiz çift index | `{status,createdAt}` + `{visibility,status,createdAt}` → `{status,visibility,createdAt}` merge |

### Bilinen Performans Sorunları (WS öncesi çözülecek)

| # | Sorun | Öncelik | Dosya |
|---|-------|---------|-------|
| PF-1 | UserProfileCacheService.getOrLoadBatch N individual Redis + N individual MongoDB | HIGH | `UserProfileCacheService.java:87` |

### Bilinen Performans Sorunları (WS fazında çözülecek)

| # | Sorun | Öncelik | Dosya |
|---|-------|---------|-------|
| PF-2 | addReaction 8+ non-pipelined Redis komutu | HIGH | `ReactionCacheService.java:37-66` |
| PF-3 | ReactionSyncProcessor per-item resolveUserEmbed + per-item MongoDB write | HIGH | `ReactionSyncProcessor.java:75-125` |
| PF-4 | MongoDB regex search COLLSCAN (text index çalışmadı) | HIGH | `DebateSessionMongoRepository.java:46` |

### Bilinen Race Conditions (WS fazında çözülecek — Lua script)

| # | Sorun | Öncelik | Dosya |
|---|-------|---------|-------|
| RC-1 | `addReaction` non-atomic check-then-act → duplicate reaction | HIGH | `ReactionCacheService.java:43` |
| RC-2 | `resolveTags()` concurrent duplicate tag → 500 | MEDIUM | `DebateService.java:216` |
| RC-3 | `Debate` entity'de `@Version` yok — double-start/end race | MEDIUM | `Debate.java` |
| RC-4 | `castVote` concurrent double vote → 500 | LOW | `VoteService.java:31` |
| RC-5 | `join` concurrent duplicate → 500 | LOW | `ParticipantService.java:32` |
