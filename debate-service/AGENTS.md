# AGENTS.md — debate-service

> Port: 8088 | Package: `com.founder.debateservice` | DB: PostgreSQL + MongoDB + Redis
> Kafka: **Producer + Consumer** | **HeaderAuthFilter only** — JwtService yok

---

## 1. Kurallar

- **HeaderAuthFilter only** — X-Gateway-Secret doğrula, X-User-* oku
- `UserPrincipal` — `record(Integer id, Collection authorities)` + `Principal`; `getName()` user ID döner
- **Cross-service FK YASAK** — tüm user referansları plain `Integer`
- **MongoTemplate** only, `MongoRepository` extend yok, sadece aggregation pipeline
- **MongoDB stream/filter YASAK** — `exists()`, aggregation veya `elemMatch` kullan
- **Redis:** Manuel cache, `@Cacheable` yok, asla source of truth değil (istisna: Reaction LIVE → Redis-first)
- **Redis OM Spring:** Document repository — `RedisRepository` extend edilir, Redis Hash tabanlı
- **Event enrichment:** Consumer'lar MongoDB okumaz — veri event payload'da taşınır
- **Cache bağımsızlığı:** Cache servisleri asla MongoDB'ye erişmez. İstisna: `UserProfileCacheService`
- **WebSocket STOMP:** Gateway `/ws/debate` + `/ws/debate/**` proxy, downstream'da `AuthChannelInterceptor` session attribute → Principal; subscription allowlist yalnız `/topic/debate/{positiveId}`, debate topic MongoDB read access kontrolünden geçer
- **Team vote kuralı:** `side=OBSERVER` ve `status=ACCEPTED` participant oy verebilir; MVP vote side bağımsız accepted participant'lar tarafından kullanılabilir ve iki aggregation birlikte tutulabilir
- **Deactivated/deleted user:** debate içerikleri korunur; MongoDB UserEmbed → `[Anonymous User]`, Redis profile cache invalidate edilir; hard delete'te plain userId korunur, kullanıcı profili projection'dan fiziksel silinir
- **Club scope:** Club profili ve genel debate listeleri herkese açıktır; CLUB debate detayı yalnız accepted club member veya accepted debate participant tarafından okunabilir
- **Club read model:** MongoDB ve Redis club snapshot'ı yalnız id, title ve banner taşır

---

## 2. Servis Dizin Yapısı

```
com.founder.debateservice/
├── DebateServiceApplication.java
├── config/                         ← BeanConfig, DebateStartupRunner, KafkaConfig, LiveKitConfig, MongoConfig, RedisConfig, RedisProperties, LuaScriptConfig, TopicConfig, WebSocketConfig
├── controller/
│   ├── debate/                     ← Debate, Participant, Vote, Action, Chat, Session, Voice controllers
│   └── presence/                   ← PresenceController (heartbeat + online)
├── document/
│   ├── debate/                     ← Session, Participant, Message, Argument, Reaction documents
│   │   └── embed/                  ← ArgumentItem, ClubEmbed, MessageItem, ParticipantItem, ReactionItem, SessionEmbed, UserEmbed
│   ├── redis/                      ← LiveDebateDocument (clubId/title/banner), LiveParticipantDocument, CachedPresenceDocument, CachedUserProfileDocument
│   ├── user/                       ← UserProfileDocument (Kafka upsert, userId unique)
│   └── social/                     ← Follow ve Block projection document'ları
├── dto/
│   ├── request/debate/             ← 11 request record
│   ├── request/presence/           ← HeartbeatRequest
│   └── response/debate/            ← response record'ları (@Builder), ClubInfo dahil
├── entity/
│   ├── BaseEntity                  ← createdAt, updatedAt, deleted | ID: Integer + IDENTITY
│   ├── debate/                     ← Debate, DebateParticipant, Vote, Tag, DebateOutcome, 9 enum
│   └── outbox/                     ← OutboxEvent, EventType (26 değer, her biri eventClass taşır)
├── event/
│   ├── argument/                   ← Argument event records
│   ├── chat/                       ← Chat event records
│   ├── debate/                     ← Debate lifecycle event records
│   ├── participant/                ← Participant event records
│   ├── reaction/                   ← Reaction event records
│   └── vote/                       ← Vote event records
├── exception/
│   ├── error/{argument,chat,club,debate,participant,reaction,tag,voice,vote}/
│   └── handler/                    ← BusinessErrorCodes, ExceptionResponse, ErrorResponseFactory, ErrorResponseWriter, DebateExceptionHandler @Order(1), GlobalExceptionHandler @Order()
├── kafka/
│   ├── TopicConfig.java            ← NewTopic (debate.events, 3 partitions) — config/ içinde
│   ├── outbox/
│   │   ├── OutboxHelper.java       ← Event publish + outbox save (same @Transactional)
│   │   └── OutboxCleanupScheduler.java ← @Scheduled outbox cleanup
│   ├── consumer/
│   │   ├── club/                   ← ClubEventConsumer
│   │   ├── debate/                 ← DebateMongoConsumer, DebateCacheConsumer, DebateWebSocketConsumer
│   │   ├── reaction/               ← ReactionFlushConsumer
│   │   ├── social/                 ← SocialEventConsumer
│   │   ├── user/                   ← UserEventConsumer
│   │   └── voice/                  ← DebateVoiceConsumer
│   └── inbound/
│       ├── club/                   ← Club inbound event records
│       ├── social/                 ← User social inbound event records
│       └── user/                   ← User/profile inbound event records
├── listener/
│   └── DebateDepletionListener.java ← Redis key expire listener → debate depletion
├── mapper/
│   ├── cache/                      ← CacheMapper
│   ├── debate/                     ← DebateMapper
│   ├── document/                   ← DocumentMapper
│   ├── event/                      ← EventMapper
│   ├── presence/                   ← PresenceMapper
│   ├── social/                     ← SocialRelationMapper
│   └── websocket/                  ← WsMapper
├── properties/
│   ├── DebateProperties.java       ← Debate business config
│   ├── RedisProperties.java        ← Redis-specific config
│   ├── ReactionProperties.java     ← Reaction emoji cap
│   └── LiveKitProperties.java      ← LiveKit server/token config
├── repository/
│   ├── debate/                     ← 5 JPA repository
│   ├── mongo/                      ← 6 MongoTemplate repository
│   ├── redis/                      ← 6 Redis OM repository (LiveDebate, LiveParticipant, Presence, UserProfile)
│   └── outbox/OutboxEventRepository
├── security/                       ← HeaderAuthFilter, UserPrincipal, SecurityConfig
├── service/
│   ├── core/                       ← DebateService, DebateServiceHelper, ParticipantService, VoteService
│   │   └── club/                   ← ClubSyncService: club.events → local Club/ClubMembership projection
│   ├── document/                   ← ArgumentService, ChatService, DebateDocumentHelper, ParticipantDocumentService, ReactionService, SessionService
│   ├── livekit/                    ← VoiceService (mic management), LiveKitRoomService (room create), LiveKitTokenService (JWT token)
│   ├── query/                      ← DebateQueryService (Redis → MongoDB)
│   ├── redis/
│   │   ├── RedisHelper             ← toStringMap, toLong, toMapEntry, toBoolean
│   │   ├── DebateLiveCacheService  ← Live debate cache
│   │   ├── DebateParticipantCacheService ← Participant cache + batch zCard
│   │   ├── DebateVoteCacheService  ← Vote counts
│   │   ├── ReactionCacheService    ← Redis-first write + Lua atomic + cell-based cap + grouped counts
│   │   ├── ReactionEmojiValidator  ← ICU4J emoji normalization + validation
│   │   ├── UserProfileCacheService ← Lazy profile cache (getOrLoad/getOrLoadBatch, MongoDB fallback)
│   │   ├── PresenceService         ← Heartbeat + scheduled stale cleanup
│   │   └── cache/                  ← CachedLiveDebate, CachedParticipant, CachedUserProfile (@Builder records)
│   └── sync/
│       ├── reaction/               ← ReactionKey, StateEntry, DebateReactionRow, TypeChange, ReactionState, ReactionSyncProcessor (SEAL + Redis-truth reconciliation final flush)
│       ├── user/                   ← UserProfileSyncService (Kafka → MongoDB + Redis)
│       └── social/                 ← SocialRelationSyncService (Kafka → MongoDB)
├── util/
│   └── PageUtils.java              ← MongoDB + in-memory paging utilities
└── websocket/
    ├── dto/                        ← WsEnvelope, WsSessionPayload, ReactionSnapshot
    ├── handler/
    │   └── WebSocketDisconnectHandler ← Disconnect → offline + depletion timer
    ├── interceptor/
    │   ├── AuthChannelInterceptor      ← STOMP CONNECT → Principal setup
    │   ├── DebateSubscriptionAuthorizationInterceptor ← /topic/debate/{id} read access
    │   ├── PresenceChannelInterceptor  ← SUBSCRIBE/UNSUBSCRIBE → online/offline
    │   └── WebSocketHandshakeInterceptor ← Gateway secret verify + user header → session
    └── publisher/
        └── WsPublisher.java            ← /topic/debate/{id} broadcast

src/main/resources/
├── application.yml                 ← spring.application.name + config.import
├── scripts/                        ← add_reaction.lua, update_reaction.lua, delete_reaction.lua, vote_delta.lua
└── db/migration/                   ← V1-V5 (enums, tables+indexes, outbox, seed, local club scope)
```

---

## 3. Data Flow Patterns

| Pattern | Akış | Kullanım |
|---------|------|----------|
| **PG-First** | Write → PG + Outbox → Debezium → Kafka → Consumer (MongoDB/Redis) | Debate, Participant, Vote |
| **Mongo-First** | Write → MongoDB direkt | Argument, Chat |
| **Redis-First** | Write → Redis (LIVE) → debate lifecycle event flush → MongoDB | Reaction |
| **Read** | GET → Redis → miss → MongoDB aggregation | Tüm read endpoint'leri |

### Event → Redis Cache Flow

```
DebateStartedEvent (enriched) → Debezium → Kafka → DebateCacheConsumer
    → CacheMapper.toCachedLiveDebate(event) → cacheLiveDebate()  ← Mongo OKUMASIZ
    → cacheParticipant(creatorId, OBSERVER, CREATOR, ACCEPTED)
```

### Reaction Sync Pattern

```
LIVE: addReaction/updateReaction/deleteReaction → ReactionCacheService (Lua atomic) → reaction state + counts hash
COMPLETED/DEPLETED/CANCELLED: ReactionFlushConsumer → finalFlush() → SEAL (sealed key) → Redis truth ↔ MongoDB reconciliation → key cleanup
```

---

## 4. API & Veri Yapıları

### API Endpoints

| Method | Path | Açıklama |
|--------|------|----------|
| POST/PUT/PATCH/DELETE | `/debate{s}/{id}` | CRUD |
| GET | `/debates` | Liste (sayfalanmış, filtrelenmiş) |
| GET | `/debates?creatorId={id}` | Liste (sayfalanmış, creator'a göre filtreli) |
| GET | `/debates/participated?userId={id}` | User'ın katılımcı olduğu debate'ler (PENDING ve DECLINED hariç) |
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
| POST | `/debates/{id}/voice/token` | LiveKit voice token al |
| POST | `/debates/{id}/mic/grant` | Belirli katılımcıya mic ver (CREATOR/MODERATOR) |
| POST | `/debates/{id}/mic/revoke` | Mic geri al (CREATOR/MODERATOR) |
| POST | `/debates/{id}/mic/request` | Mic talep et (accepted non-observer) |
| POST | `/debates/{id}/mic/team` | Tüm tarafa mic ver (FOR/AGAINST) |
| POST | `/debates/{id}/mic/mute-all` | Moderator dışındakilerin hepsini sustur |
| POST/GET | `/presence/heartbeat` `/presence/online` | Presence |
| WS | `/ws/debate` | STOMP endpoint (SockJS fallback) |
| SUBSCRIBE | `/topic/debate/{id}` | Debate event broadcast |

Debate oluşturma ayarlarında nullable `clubId` bulunur. `CLUB` visibility için club gerekir; club id oluşturma sonrasında PUT/PATCH ile değiştirilemez. `GET /debates` ve `GET /debates/live` club scope filtresi olmadan genel listeleme yapar.

Reaction type serbest Unicode emoji'dir: tek grafem kümesi zorunlu, NFC normalize + VS16 (U+FE0F) strip uygulanır, `Cc/Cf (ZWJ hariç)/Co` ve toplam `Mn ≥ 2` (VS16 strip sonrası) reddedilir, UTF-8 ≤ 32 byte ve ≤ 8 code point; doğrulama `ReactionEmojiValidator` (ICU4J) yapar, geçersiz girdi `REACTION_TYPE_INVALID(436)` döner. Cap `reactions.max-count-cells` yalnızca yeni counts hücresi açan ADD'leri durdurur (update hücre yaratabilir — bilinçli); cap aşımı sessiz no-op'tur. Canlı okuma tüm emoji sayılarını HGETALL ile döndürür (cap ile üst-sınırlı, sıfır hücreler filtrelenir); WS REACTION_UPDATED snapshot'ı aynı tam küme içerir; payload'ta `userReaction` yok, `actorUserId` + `actorEmoji` taşınır — abone kendi tepkisini self REST response'undan bilir, broadcast'ten okumaz. Quick-bar emoji seti backend konfigürasyonuna bağlı değildir; backend tüm emojileri kabul eder.

`GET /debates/{id}/arguments` REST okumasındaki her argument, isteği yapan kullanıcının kendi tepkisini `myReaction` alanında döndürür: LIVE'da `debate:reaction:state:` hash'i üzerinde tek round-trip HMGET, bu alan flush sonrası temizlendiğinde `debate_reactions` aggregation fallback kullanılır. Alan yalnız REST argument sayfa okumasında dolar; ARGUMENT_ADDED ve ARGUMENT_UPDATED WS broadcast payload'ları dahil tüm WS payload'larında `myReaction` null'dır — abone kendi tepkisini bu REST okumasından bilir, broadcast'ten okumaz. Mutation response'ları (POST/PUT argument) ve moderasyon report evidence içeriği de `myReaction` taşımaz.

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
| `debate:reactions:{id}` | Hash | 2h | Grouped counts (field: {argId}:{emoji}; yeni hücre cap'i: `reactions.max-count-cells`) |
| `debate:reaction:state:{id}` | Hash | 2h | Reaction state (field: {argId}:{uid} → `{type}\|{epochMillis}`) |
| `debate:reactions:sealed:{id}` | String | flush TTL | Flush SEAL, flush sırasında reaction yazımlarını kapatır |
| `debate:deplete:{id}` | String | 300s | Moderator absence depletion timer |
| `ratelimit:{key}:{route}` | String | configurable | Rate limit counter |

### MongoDB Documents

| Document | Collection | Key | Indexes |
|----------|-----------|-----|---------|
| DebateSessionDocument | `debate_sessions` | debateId (unique) | status+visibility+createdAt, creator.userId, tags+status, club.clubId+status+createdAt |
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
| `clubs` | PK, active(created_at), active(creator_user_id) |
| `club_memberships` | PK, uq(club_id,user_id), idx(club_id,status), idx(club_id,status,role), idx(user_id,status) |
| `debates` | idx(club_id,status,created_at) partial active |

---

## 5. Kafka & Event Patterns

### Outbox + Debezium CDC

```
CoreService.save() + OutboxHelper.saveOutbox() — same @Transactional
    → Debezium CDC → Kafka "debate.events" (3 partitions)
    → 5 consumer groups: debate-mongo-sync, debate-cache-sync, debate-websocket-sync, debate-livekit-sync, debate-reaction-sync
```

`club.events` topic'ini mevcut `debate-club-sync` consumer group'u tüketir. `ClubEventConsumer`, `ClubUpdatedEvent` geldiğinde PostgreSQL projection'ı için `ClubSyncService`, MongoDB `DebateSessionDocument.club` snapshot'ları için `SessionService` ve Redis LIVE snapshot'ları için `DebateLiveCacheService` çağırır. Her iki read model yalnız id, title ve banner alanlarını taşır; bu güncellemeler için yeni consumer group'u açılmaz.

### Kafka Error Handling

Tüm consumer'lar `DefaultErrorHandler`: 3 retry (FixedBackOff 2s) → DLT

### Deactivated/Deleted User Handling

| Katman | Deactivation | Hard Delete |
|--------|-------------|-------------|
| PG | DOKUNMA | DOKUNMA |
| MongoDB | `accountStatus=DEACTIVATED`, `[Anonymous User]`, PII null | Profile document fiziksel silinir; embed kullanıcı ID'si korunur, görünen alanlar anonimleştirilir |
| Redis user:profile | Invalidate | Invalidate |

### Social Graph Projection

`social.events` topic'indeki sosyal event'ler `debate-social-sync` consumer'ı üzerinden tüketilir. `user.events` user profile, `club.events` club projection'ı için ayrı consumer'lara sahiptir. Debate-service yalnızca follow ve block edge projection'larını günceller; teknik event ID MongoDB'ye yazılmaz. Follow ve block edge document'ları unique compound index ile tutulur; unfollow/unblock işlemleri fiziksel delete ile idempotent biçimde uygulanır. Consumer retry ve DLT davranışı mevcut üç retry/iki saniye standardını kullanır.

Club erişimi ile debate detay erişimi ayrıdır: Club profili ve genel debate listeleri membership veya kick durumundan bağımsızdır. CLUB debate detayında accepted club membership veya accepted debate participant şartı aranır. Membership durumu ayrıca Club'a veya CLUB debate'e doğrudan katılım kararını etkiler.

---

## 6. Test & Fazlar

| Faz | İçerik | Durum |
|-----|--------|-------|
| Phase 2 — Debate Core | CRUD, participant, vote, outbox, MongoDB, Redis | ✅ |
| Phase 4 — Redis Reactions + CDC | Redis-first reactions, Debezium CDC, document normalization | ✅ |
| Phase 5 — Redis Lazy Cache | Tests, Swagger, Rate Limit, Production fixes | ✅ |
| Phase 6 — Performance | Event enrichment, LAZY fetch, PG indexes, Lua atomic, Redis pipeline | ✅ |
| Phase 7 — Redis OM | Redis OM migration, reaction bulk sync | ✅ |
| Phase 8 — WebSocket | STOMP real-time, depletion timer, presence via subscribe | ✅ |
| Phase 9 — File Service | S3 presigned URLs, profile pictures ve Club banner | ✅ |
| Phase 10 — User Debate Lookup | Creator filter, participated endpoint | ✅ |
| Phase 11 — LiveKit Voice | Voice chat: token, mic grant/revoke/request/team/mute-all | ✅ |
| Phase 12 — File Cleanup | Debate file chain removed, profile-picture event bridge to user-service | ✅ |
| Phase 13 — Club Scope | Local Club/Membership projection, CLUB visibility, membership-aware join, lifecycle recipient merge, minimal read-model snapshot | ✅ |

**1176 test (921 unit + 255 IT)** — 0 failure, 0 error

---

## 7. Güncel Sorunlar

### Race Condition (Kabul edildi)

| Sorun | Koruma |
|-------|--------|
| `castVote` concurrent double vote → 500 | UNIQUE constraint koruyor, WS'te 409 yapılacak |
| `join` concurrent duplicate → 500 | UNIQUE constraint koruyor, WS'te 409 yapılacak |
