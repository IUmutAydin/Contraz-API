# AGENTS.md — debate-service

> Port: 8088 | Package: `com.founder.debateapp` | DB: PostgreSQL + MongoDB + Redis
> Kafka: **Producer + Consumer** | **HeaderAuthFilter only** — JwtService yok

---

## 1. Kurallar

- **HeaderAuthFilter only** — X-Gateway-Secret doğrula, X-User-* oku
- `UserPrincipal` — `record(Integer id, String email, Collection authorities)`
- **Cross-service FK YASAK** — tüm user referansları plain `Integer`
- **MongoTemplate** only, `MongoRepository` extend yok, sadece aggregation pipeline
- **MongoDB stream/filter YASAK** — `exists()`, aggregation veya `elemMatch` kullan
- **Redis:** Manuel cache, `@Cacheable` yok, asla source of truth değil (istisna: Reaction LIVE → Redis-first)
- **Event enrichment:** Consumer'lar MongoDB okumaz — veri event payload'da taşınır
- **Cache bağımsızlığı:** Cache servisleri asla MongoDB'ye erişmez. İstisna: `UserProfileCacheService`
- **Oy kuralı:** SADECE `side=OBSERVER` ve `status=ACCEPTED` participant oy verebilir
- **Deleted user:** PG dokunulmaz, MongoDB UserEmbed → `[Deleted User]`, Redis invalidate

---

## 2. Servis Dizin Yapısı

```
com.founder.debateapp/
├── config/                         ← BeanConfig, KafkaConfig, MongoConfig, RedisConfig, RedisProperties, LuaScriptConfig
├── controller/
│   ├── debate/                     ← Debate, Participant, Vote, Action, Chat, Session controllers
│   └── presence/                   ← PresenceController (heartbeat + online)
├── document/
│   ├── debate/                     ← Session, Participant, Message, Argument, Reaction documents
│   │   └── embed/                  ← ArgumentItem, MessageItem, ParticipantItem, ReactionItem, SessionEmbed, UserEmbed
│   └── user/                       ← UserProfileDocument (Kafka upsert, userId unique)
├── dto/
│   ├── request/debate/             ← 11 request record
│   ├── request/presence/           ← HeartbeatRequest
│   └── response/debate/            ← 10 response record (@Builder)
├── entity/
│   ├── BaseEntity                  ← createdAt, updatedAt, deleted | ID: Integer + IDENTITY
│   ├── debate/                     ← Debate, DebateParticipant, Vote, Tag, DebateOutcome, 9 enum
│   ├── outbox/                     ← OutboxEvent, EventType (24 değer, her biri eventClass taşır)
│   └── event/                      ← 24 outbox event record + 5 Kafka inbound event
├── exception/
│   ├── error/debate/               ← 19 domain exception
│   └── handler/                    ← BusinessErrorCodes (400-416), DebateExceptionHandler @Order(1), GlobalExceptionHandler @Order()
├── kafka/
│   ├── TopicConfig.java            ← NewTopic (debate.events, 3 partitions)
│   ├── outbox/OutboxHelper.java    ← Event publish + outbox save (same @Transactional)
│   └── consumer/
│       ├── UserEventConsumer       ← user.events → UserProfileSyncService
│       ├── DebateMongoConsumer     ← debate.events (debate-mongo-sync) → MongoDB
│       ├── DebateCacheConsumer     ← debate.events (debate-redis-sync) → Redis
│       └── ReactionFlushConsumer   ← debate.events (debate-reaction-sync) → reaction final flush
├── mapper/                         ← DebateMapper, CacheMapper (event→cache), DocumentMapper, EventMapper
├── repository/
│   ├── debate/                     ← 5 JPA repository
│   ├── mongo/                      ← 6 MongoTemplate repository
│   └── outbox/OutboxEventRepository
├── security/                       ← HeaderAuthFilter, UserPrincipal, SecurityConfig
└── service/
    ├── core/                       ← DebateService, DebateServiceHelper, ParticipantService, VoteService
    ├── document/                   ← ArgumentService, ChatService, ReactionService, DebateDocumentHelper, SessionService
    ├── query/                      ← DebateQueryService (Redis → MongoDB)
    ├── redis/
    │   ├── RedisHelper             ← toStringMap, toLong, toMapEntry, toBoolean
    │   ├── DebateLiveCacheService  ← Live debate cache (event→cache, Mongo-bağımsız)
    │   ├── DebateParticipantCacheService ← Participant cache + batch zCard
    │   ├── DebateVoteCacheService  ← Vote counts
    │   ├── ReactionCacheService    ← Redis-first write + Lua atomic + grouped counts
    │   ├── UserProfileCacheService ← Lazy profile cache (getOrLoad/getOrLoadBatch, MongoDB fallback)
    │   ├── PresenceService         ← Heartbeat + scheduled stale cleanup
    │   └── cache/                  ← CachedLiveDebate, CachedParticipant, CachedUserProfile (@Builder records)
    └── sync/
        ├── reaction/               ← PendingReaction, ReactionSyncProcessor (@Scheduled 5s flush)
        └── user/                   ← UserProfileSyncService (Kafka → MongoDB + Redis)

src/main/resources/
├── application.yml                 ← spring.application.name + config.import
├── scripts/                        ← add_reaction.lua, update_reaction.lua, delete_reaction.lua
└── db/migration/                   ← V1-V4 (enums, tables+indexes, outbox, seed)
```

---

## 3. Data Flow Patterns

| Pattern | Akış | Kullanım |
|---------|------|----------|
| **PG-First** | Write → PG + Outbox → Debezium → Kafka → Consumer (MongoDB/Redis) | Debate, Participant, Vote |
| **Mongo-First** | Write → MongoDB direkt | Argument, Chat |
| **Redis-First** | Write → Redis (LIVE) → scheduled flush → MongoDB | Reaction |
| **Read** | GET → Redis → miss → MongoDB aggregation | Tüm read endpoint'leri |

### Event → Redis Cache Flow

```
DebateStartedEvent (enriched) → Debezium → Kafka → DebateCacheConsumer
    → CacheMapper.toCachedLiveDebate(event) → cacheLiveDebate()  ← Mongo OKUMASIZ
    → cacheParticipant(creatorId, OBSERVER, CREATOR, ACCEPTED)
```

### Reaction Sync Pattern

```
LIVE: addReaction/updateReaction/deleteReaction → ReactionCacheService (Lua atomic) → Redis + pending queue
    → ReactionSyncProcessor @Scheduled(5s) → per-item flush → ReactionService (MongoDB)
COMPLETED: ReactionFlushConsumer → finalFlush() → delete Redis keys
```

---

## 4. API & Veri Yapıları

### API Endpoints

| Method | Path | Açıklama |
|--------|------|----------|
| POST/PUT/PATCH/DELETE | `/debate{s}/{id}` | CRUD |
| GET | `/debates` | Liste (sayfalanmış, filtrelenmiş) |
| GET | `/debates/live` | Canlı tartışmalar (Redis) |
| POST | `/debates/{id}/start\|end\|cancel` | Lifecycle |
| POST | `/debates/{id}/join\|invite\|accept\|decline\|leave` | Participant |
| POST/DELETE | `/debates/{id}/kick\|moderator/{userId}` | Participant yönetim |
| POST | `/debates/{id}/vote` | Oy ver |
| POST/PUT/DELETE | `/debates/{id}/argument{s}/{argId}` | Argument CRUD |
| GET | `/debates/{id}/arguments` | Argument listesi (cursor-based) |
| POST/PUT/DELETE | `/debates/{id}/argument/{argId}/react` | Reaction (Redis-first) |
| GET | `/debates/{id}/argument/{argId}/reactions` | Reaction listesi (MongoDB) |
| POST/PUT/DELETE | `/debates/{id}/chat{/{msgId}}` | Chat |
| GET | `/debates/{id}/chat` | Chat mesajları (cursor-based) |
| GET | `/debates/{id}/participants{/live}` | Participant listesi |
| GET | `/debates/{id}/votes` | Oy sayıları |
| PATCH | `/debates/{id}/side/{userId}` | Taraf değiştir |
| POST/GET | `/presence/heartbeat` `/presence/online` | Presence |

### Redis Key Yapısı

| Key Pattern | Type | TTL | Açıklama |
|-------------|------|-----|----------|
| `debate:live:{id}` | Hash | 2h | Live debate metadata |
| `debate:live:ids` | Set | 2h | Cached live debate ID'leri |
| `debate:votes:{id}` | Hash | 2h | FOR/AGAINST counts |
| `debate:participant:{id}:{uid}` | Hash | 2h | side/role/status |
| `debate:participants:{id}` | ZSet | 2h | Participant IDs (score: timestamp) |
| `user:profile:{uid}` | Hash | 12h | User profile cache |
| `presence:user:{uid}` | Hash | 60s | Heartbeat |
| `presence:online` | Set | 60s | Online user set |
| `debate:reactions:{id}` | Hash | 2h | Grouped counts (field: {argId}:{type}) |
| `debate:reaction:user:{id}:{uid}` | Hash | 2h | Duplicate check (argId → type) |
| `debate:reaction:users:{id}` | Set | 2h | Cleanup index |
| `debate:reactions:pending:{id}` | List | 2h | MongoDB flush queue |

### MongoDB Documents

| Document | Collection | Key | Indexes |
|----------|-----------|-----|---------|
| DebateSessionDocument | `debate_sessions` | debateId (unique) | status+visibility+createdAt, creator.userId, tags+status |
| DebateArgumentDocument | `debate_arguments` | session.debateId + argumentId | userId, debateId+argumentId |
| DebateMessageDocument | `debate_messages` | session.debateId + messageId | userId, debateId+messageId |
| DebateReactionDocument | `debate_reactions` | session.debateId + argumentId + user.userId | userId, debateId+argId+userId |
| UserProfileDocument | `user_profiles` | userId (unique) | — |

### PG Indexes

| Tablo | Index |
|-------|-------|
| `debates` | PK, uq(creator_id, title) |
| `debate_participants` | PK, uq(debate_id, user_id), idx(debate_id, status) |
| `votes` | PK, uq(debate_id, voter_id), idx(debate_id, side) |
| `debate_outcomes` | PK, uq(debate_id) |
| `tags` | PK, uq(name) |
| `outbox_events` | PK, idx(created_at) |

---

## 5. Kafka & Event Patterns

### Outbox + Debezium CDC

```
CoreService.save() + OutboxHelper.saveOutbox() — same @Transactional
    → Debezium CDC → Kafka "debate.events" (3 partitions)
    → 3 consumer groups: debate-mongo-sync, debate-redis-sync, debate-reaction-sync
```

### Kafka Error Handling

Tüm consumer'lar `DefaultErrorHandler`: 3 retry (FixedBackOff 2s) → DLT

### Deleted User Handling

| Katman | Soft Delete | Hard Delete |
|--------|-------------|-------------|
| PG | DOKUNMA | DOKUNMA |
| MongoDB | `deleted=true`, `[Deleted User]`, PII null | Document sil |
| Redis user:profile | Invalidate | Invalidate |

---

## 6. Test & Fazlar

| Faz | İçerik | Durum |
|-----|--------|-------|
| Phase 2 — Debate Core | CRUD, participant, vote, outbox, MongoDB, Redis | ✅ |
| Phase 5 — Redis Reactions + CDC | Redis-first reactions, Debezium CDC, document normalization | ✅ |
| Phase 6 — Production | Tests, Swagger, Rate Limit, Production fixes | ✅ |
| Phase 7 — Performance | Event enrichment, LAZY fetch, PG indexes, Lua atomic, Redis pipeline | ✅ |
| Phase 8 — WebSocket | STOMP tabanlı real-time iletişim | Planlandı |

**510 test** — 0 failure, 0 error

---

## 7. Güncel Sorunlar

### Performans (WS fazında değerlendirilecek)

| Sorun | Öncelik |
|-------|---------|
| ReactionSyncProcessor per-item `resolveUserEmbed` + MongoDB write (scheduled thread, API'yi bloklamıyor) | LOW |

### Race Condition (Kabul edildi)

| Sorun | Koruma |
|-------|--------|
| `castVote` concurrent double vote → 500 | UNIQUE constraint koruyor, WS'te 409 yapılacak |
| `join` concurrent duplicate → 500 | UNIQUE constraint koruyor, WS'te 409 yapılacak |
