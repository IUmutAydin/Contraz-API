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

```text
com.founder.debateservice/
├── DebateServiceApplication.java
├── config/                         ← DebateStartupRunner, JacksonConfig, KafkaConfig, LiveKitConfig, MongoConfig, OpenApiConfig, RedisConfig, RedisProperties, LuaScriptConfig, TopicConfig, WebSocketConfig
├── controller/
│   ├── debate/                     ← Debate, Participant, Vote, Action, Chat, Session, Moderation, Voice controllers
│   └── presence/                   ← PresenceController (yalnız GET /presence/online)
├── document/
│   ├── debate/                     ← Session, Participant, Message, Argument, Reaction documents
│   │   └── embed/                  ← ArgumentItem, ClubEmbed, MessageItem, ParticipantItem, ReactionItem, SessionEmbed, UserEmbed
│   ├── redis/                      ← LiveDebateDocument (clubId/title/banner), LiveParticipantDocument, CachedPresenceDocument, CachedUserProfileDocument
│   ├── user/                       ← UserProfileDocument (Kafka upsert, userId unique)
│   └── social/                     ← Follow ve Block projection document'ları
├── dto/
│   ├── request/debate/             ← 15 request record
│   ├── request/moderation/         ← moderation report request record
│   ├── response/debate/            ← response record'ları (@Builder), ClubInfo dahil
│   ├── response/moderation/        ← moderation report response record
│   └── response/presence/          ← PresenceUserResponse
├── entity/
│   ├── BaseEntity                  ← createdAt, updatedAt, deleted | ID: Integer + IDENTITY
│   ├── debate/                     ← Debate, DebateParticipant, Vote, MvpVote, Tag, DebateOutcome + 9 enum (MvpVoteResult dahil)
│   └── outbox/                     ← OutboxEvent, EventType (29 değer, her biri eventClass taşır)
├── event/
│   ├── argument/                   ← Argument event records
│   ├── chat/                       ← Chat event records
│   ├── debate/                     ← Debate lifecycle event records
│   ├── moderation/                 ← ModerationReportCreatedEvent (outbox)
│   ├── participant/                ← Participant event records
│   ├── reaction/                   ← Reaction event records
│   └── vote/                       ← Vote/MvpVote event records
├── exception/
│   ├── error/{argument,chat,club,debate,moderation,participant,reaction,tag,voice,vote}/
│   └── handler/                    ← BusinessErrorCodes, ExceptionResponse, ErrorResponseFactory, ErrorResponseWriter, DomainExceptionHandler @Order(1), GlobalExceptionHandler @Order()
├── kafka/
│   ├── TopicConfig.java            ← NewTopic: debate.events + moderation.events + moderation.debate.events (3 partitions); DLT: debate.events.DLT, moderation.debate.events.DLT — config/ içinde
│   ├── outbox/
│   │   ├── OutboxHelper.java       ← Event publish + outbox save (same @Transactional)
│   │   └── OutboxCleanupScheduler.java ← @Scheduled outbox cleanup
│   ├── consumer/
│   │   ├── club/                   ← ClubEventConsumer
│   │   ├── debate/                 ← DebateMongoConsumer, DebateCacheConsumer, DebateWebSocketConsumer
│   │   ├── moderation/             ← ModerationEventConsumer (moderation.debate.events → debate-moderation-content-sync)
│   │   ├── reaction/               ← ReactionFlushConsumer
│   │   ├── social/                 ← SocialEventConsumer
│   │   ├── user/                   ← UserEventConsumer
│   │   └── voice/                  ← DebateVoiceConsumer
│   └── inbound/
│       ├── club/                   ← Club inbound event records
│       ├── moderation/             ← debate content removal inbound event
│       ├── social/                 ← User social inbound event records
│       └── user/                   ← User/profile inbound event records
├── listener/
│   ├── DebateDepletionListener.java ← Redis key expire listener → debate depletion
│   └── ParticipantGraceExpirationListener.java ← `debate:participant:grace:` key expire → participant leave fallback
├── mapper/
│   ├── cache/                      ← CacheMapper
│   ├── debate/                     ← DebateMapper
│   ├── document/                   ← DocumentMapper
│   ├── event/                      ← EventMapper
│   ├── presence/                   ← PresenceMapper
│   ├── social/                     ← SocialRelationMapper
│   └── websocket/                  ← WsMapper
├── properties/
│   ├── ReactionProperties.java     ← Reaction emoji cap
│   └── LiveKitProperties.java      ← LiveKit server/token config
├── repository/
│   ├── debate/                     ← 6 JPA repository (Debate, DebateParticipant, Vote, MvpVote, Tag, DebateOutcome)
│   ├── club/                       ← ClubRepository, ClubMembershipRepository
│   ├── mongo/                      ← 7 MongoTemplate repository (Session, Argument, Message, Reaction, Participant, UserProfile, SocialRelation)
│   ├── redis/                      ← 6 Redis OM repository (LiveDebate, LiveParticipant, Presence, UserProfile)
│   └── outbox/OutboxEventRepository
├── security/                       ← HeaderAuthFilter, UserPrincipal, SecurityConfig
├── service/
│   ├── access/DebateBlockAccessGuard ← block ilişkisi debate katılım/okuma guard'ı
│   ├── core/
│   │   ├── debate/                 ← DebateService, DebateServiceHelper
│   │   ├── participant/            ← ParticipantService
│   │   ├── tag/                    ← tag servis
│   │   ├── vote/                   ← VoteService
│   │   └── club/                   ← ClubSyncService: club.events → local Club/ClubMembership projection
│   ├── document/                   ← ArgumentService, ChatService (WS yayını), DebateDocumentHelper, ParticipantDocumentService, ReactionService, SessionService, SocialRelationDocumentService
│   ├── livekit/                    ← VoiceService (mic management), LiveKitRoomService (room create), LiveKitTokenService (JWT token), VoiceAttributesState, VoiceRoomSettings, VoiceSpeakerSnapshot, VoiceStateService
│   ├── moderation/                 ← DebateReportService (moderation.events outbox), DebateContentActionService, evidence sınıfı
│   ├── query/                      ← DebateQueryService (Redis → MongoDB)
│   ├── redis/
│   │   ├── RedisHelper             ← toStringMap, toLong, toMapEntry, toBoolean
│   │   ├── DebateLiveCacheService  ← Live debate cache
│   │   ├── DebateParticipantCacheService ← Participant cache + batch zCard
│   │   ├── DebateVoteCacheService  ← Vote counts
│   │   ├── DebateMvpVoteCacheService ← MVP vote counts
│   │   ├── ReactionCacheService    ← Redis-first write + Lua atomic + cell-based cap + grouped counts
│   │   ├── ReactionEmojiValidator  ← ICU4J emoji normalization + validation
│   │   ├── UserProfileCacheService ← Lazy profile cache (getOrLoad/getOrLoadBatch, MongoDB fallback)
│   │   ├── PresenceService         ← setOnline/setOffline/getOnlineUsers (heartbeat yok, schedule yok)
│   │   └── PresenceTimerService    ← participant grace key + depletion timer key
│   └── sync/
│       ├── reaction/               ← ReactionKey, StateEntry, DebateReactionRow, TypeChange, ReactionState, ReactionSyncProcessor (SEAL + Redis-truth reconciliation final flush)
│       └── user/                   ← UserProfileSyncService (Kafka → MongoDB + Redis)
├── util/
│   └── PageUtils.java              ← MongoDB + in-memory paging utilities
└── websocket/
    ├── dto/                        ← WsEnvelope, WsSessionPayload, ReactionSnapshot
    ├── handler/
    │   └── WebSocketDisconnectHandler ← Disconnect → offline + depletion timer
    ├── interceptor/
    │   ├── AuthChannelInterceptor      ← STOMP CONNECT → Principal setup
    │   ├── DebateSubscriptionAuthorizationInterceptor ← /topic/debate/{id} read access
    │   ├── PresenceChannelInterceptor  ← SUBSCRIBE → online (UNSUBSCRIBE no-op; offline yalnız disconnect)
    │   └── WebSocketHandshakeInterceptor ← Gateway secret verify + user header → session
    └── publisher/
        └── WsPublisher.java            ← /topic/debate/{id} broadcast

src/main/resources/
├── application.yml                 ← spring.application.name + config.import
├── scripts/                        ← add_reaction.lua, update_reaction.lua, delete_reaction.lua, vote_delta.lua
└── db/migration/                   ← V1-V6 (enums, tables+indexes, outbox+tags, club memberships, mvp votes, capacity limits)
```

> Not: `ARGUMENT_ADDED`, `REACTION_ADDED`, `CHAT_MESSAGE_SENT` EventType değerleri outbox'a yazılmaz; ArgumentService/ChatService/ReactionService Mongo-first akışta WsPublisher ile doğrudan WS yayını yapar.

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
| POST/GET | `/debates` | Debate oluşturma / liste (sayfalanmış, filtrelenmiş) |
| GET | `/debates?creatorId={id}` | Liste (sayfalanmış, creator'a göre filtreli) |
| GET | `/debates/participated?userId={id}` | User'ın katılımcı olduğu debate'ler (PENDING ve DECLINED hariç) |
| GET | `/debates/live` | Canlı tartışmalar (Redis) |
| GET | `/debates/tags` | Tag listesi |
| GET/PUT/PATCH/DELETE | `/debates/{id}` | Debate detay + CRUD |
| POST | `/debates/{id}/start\|end\|cancel` | Lifecycle |
| POST | `/debates/{id}/reports` | Debate moderation report'u açar |
| POST | `/debates/{id}/join\|invite\|accept\|decline\|leave` | Participant |
| GET | `/debates/{id}/participants/me` | Kendi üyelik durumu; kayıt yoksa 204 |
| GET | `/debates/{id}/participants/invite-search` | Invite adayı kullanıcı sayfalı arama (block filtreli) |
| POST | `/debates/{id}/approve/{userId}` | `JOIN_REQUESTED` üyeliğin onayı |
| POST | `/debates/{id}/unkick/{userId}` | Kicked üyeyi LEFT durumuna döndürme |
| DELETE | `/debates/{id}/kick/{userId}` | Kick |
| POST/DELETE | `/debates/{id}/moderator/{userId}` | Moderator atama/kaldırma |
| POST | `/debates/{id}/vote` | Oy ver |
| POST | `/debates/{id}/mvp-vote` | MVP oy ver (side-bağımsız) |
| GET | `/debates/{id}/votes` | Team vote sayıları |
| GET | `/debates/{id}/mvp-votes` | MVP vote sayıları (opsiyonel candidate filtresi) |
| POST | `/debates/{id}/vote/open\|close` | Team vote açma/kapatma (moderator) |
| POST/PUT/DELETE | `/debates/{id}/argument{s}/{argId}` | Argument CRUD |
| GET | `/debates/{id}/arguments` | Argument listesi (cursor-based) |
| POST | `/debates/{id}/argument/{argId}/reports` | Argument moderation report'u açar |
| POST/PUT/DELETE | `/debates/{id}/argument/{argId}/react` | Reaction (Redis-first) |
| GET | `/debates/{id}/argument/{argId}/reactions` | Reaction listesi (MongoDB) |
| POST/PUT/DELETE | `/debates/{id}/chat{/{msgId}}` | Chat |
| GET | `/debates/{id}/chat` | Chat mesajları (cursor-based) |
| POST | `/debates/{id}/chat/{msgId}/reports` | Chat mesajı moderation report'u açar |
| GET | `/debates/{id}/participants{/live}` | Participant listesi |
| PATCH | `/debates/{id}/side/{userId}` | Taraf değiştir (moderator) |
| POST | `/debates/{id}/voice/token` | LiveKit voice token al |
| POST | `/debates/{id}/voice/token/refresh` | Voice token yenile |
| POST | `/debates/{id}/mic/grant` | Belirli katılımcıya mic ver (CREATOR/MODERATOR) |
| POST | `/debates/{id}/mic/revoke` | Mic geri al (CREATOR/MODERATOR) |
| POST | `/debates/{id}/mic/grant-all` | Hepsine mic ver (moderator dışı herkese) |
| POST | `/debates/{id}/mic/request` | Mic talep et (ACCEPTED; OBSERVER dahil — Observer mic izni Rule 28) |
| POST | `/debates/{id}/mic/team` | Tüm tarafa mic ver (FOR/AGAINST) |
| POST | `/debates/{id}/mic/mute-all` | Moderator dışındakilerin hepsini sustur |
| POST | `/debates/{id}/voice/hand/lower` | Kendi elini indirme |
| POST | `/debates/{id}/voice/hand/{userId}/clear` | Moderator hand-raise temizleme |
| DELETE/POST | `/admin/moderation/content/debates/{debateId}` + `/restore` | Debate içerik kaldırma/geri getirme (moderation aksiyonu) |
| DELETE/POST | `/admin/moderation/content/debates/{debateId}/chat/{messageId}` + `/restore` | Chat mesajı mod aksiyonu |
| DELETE/POST | `/admin/moderation/content/debates/{debateId}/argument/{argumentId}` + `/restore` | Argument mod aksiyonu |
| GET | `/presence/online` | Online kullanıcı listesi |
| WS | `/ws/debate` | STOMP endpoint (SockJS fallback) |
| SUBSCRIBE | `/topic/debate/{id}` | Debate event broadcast |

Voice speaker capacity: konuşmacı tavanı `maxSpeakers=10` (`livekit.max-speakers`, env `LIVEKIT_MAX_SPEAKERS`) `mic/grant`, `mic/team`, `grant-all` noktalarında canlı `listParticipants` + `permission.canPublish` sayımıyla (creator/moderator hariç) zorlanır, aşım `VOICE_SPEAKER_CAPACITY_REACHED(452)` döner.

Debate oluşturma ayarlarında nullable `clubId` bulunur. `CLUB` visibility için club gerekir; club id oluşturma sonrasında PUT/PATCH ile değiştirilemez. `GET /debates` ve `GET /debates/live` club scope filtresi olmadan genel listeleme yapar.

Reaction type serbest Unicode emoji'dir: tek grafem kümesi zorunlu, NFC normalize + VS16 (U+FE0F) strip uygulanır, `Cc/Cf (ZWJ hariç)/Co` ve toplam `Mn ≥ 2` (VS16 strip sonrası) reddedilir, UTF-8 ≤ 32 byte ve ≤ 8 code point; doğrulama `ReactionEmojiValidator` (ICU4J) yapar, geçersiz girdi `REACTION_TYPE_INVALID(436)` döner. Cap `reactions.max-count-cells` yalnızca yeni counts hücresi açan ADD'leri durdurur (update hücre yaratabilir — bilinçli); cap aşımı sessiz no-op'tur. Canlı okuma tüm emoji sayılarını HGETALL ile döndürür (cap ile üst-sınırlı, sıfır hücreler filtrelenir); WS REACTION_UPDATED snapshot'ı aynı tam küme içerir; payload'ta `userReaction` yok, `actorUserId` + `actorEmoji` taşınır — abone kendi tepkisini self REST response'undan bilir, broadcast'ten okumaz. Quick-bar emoji seti backend konfigürasyonuna bağlı değildir; backend tüm emojileri kabul eder.

`GET /debates/{id}/arguments` REST okumasındaki her argument, isteği yapan kullanıcının kendi tepkisini `myReaction` alanında döndürür: LIVE'da `debate:reaction:state:` hash'i üzerinde tek round-trip HMGET, bu alan flush sonrası temizlendiğinde `debate_reactions` aggregation fallback kullanılır. Alan yalnız REST argument sayfa okumasında dolar; ARGUMENT_ADDED ve ARGUMENT_UPDATED WS broadcast payload'ları dahil tüm WS payload'larında `myReaction` null'dır — abone kendi tepkisini bu REST okumasından bilir, broadcast'ten okumaz. Mutation response'ları (POST/PUT argument) ve moderasyon report evidence içeriği de `myReaction` taşımaz.

### Redis Key Yapısı (Redis OM + keyset gerçekleri)

Redis cache gövdeleri Redis OM document'larıdır: `LiveDebateDocument`, `LiveParticipantDocument` ve `CachedUserProfileDocument` `@Document(timeToLive = 43200)` (12h — TTL'i annotation sürer, `redis.debate-ttl-seconds` ile karışmaz), `LiveParticipantDocument` id alanı `debateId:userId` composite; `CachedPresenceDocument` TTL'sizdir (presence disconnect ile silinir). Uygulama seviyesi TTL `RedisProperties.debateTtlSeconds` (Java default 7200) config-server `debate-service.yml` üzerinden `redis.debate-ttl-seconds: 43200` (12h) olarak override edilir; vote/mvp-vote/reaction Lua EXPIRE'leri ve SEAL key bu property'yi kullanır.

| Key Pattern | Type | TTL | Açıklama |
|-------------|------|-----|----------|
| Live debate/participant/user-profile OM keys | Hash | 43200s | Redis OM document kayıtları; TTL `@Document(timeToLive = 43200)` annotation'ı (yukarıdaki paragraf) |
| `debate:participants:{id}` | ZSet | 43200s (hard-coded) | Participant userId index (member: userId, score: System.currentTimeMillis); `addParticipantToSet` `Duration.ofSeconds(43200)` expire uygular |
| `debate:mvp-votes:{id}` | Hash | `redis.debate-ttl-seconds` (runtime 43200) | MVP counts (field: candidateId); `mvp_vote_delta.lua` her yazımda EXPIRE |
| `debate:votes:{id}` | Hash | `redis.debate-ttl-seconds` (runtime 43200) | FOR/AGAINST counts; `vote_delta.lua` her yazımda EXPIRE (+ `cacheVoteStatus` EXPIRE) |
| `debate:reaction:state:{id}` | Hash | `redis.debate-ttl-seconds` (runtime 43200, kayan) | Reaction state (field: {argId}:{uid} → `{type}\|{epochMillis}`); add/update/delete Lua her yazımda EXPIRE |
| `debate:reactions:{id}` | Hash | `redis.debate-ttl-seconds` (runtime 43200, kayan) | Grouped counts (field: {argId}:{emoji}; yeni hücre cap'i: `reactions.max-count-cells`) |
| `debate:reactions:sealed:{id}` | String | `redis.debate-ttl-seconds` (runtime 43200) | Flush SEAL `ReactionSyncProcessor.finalFlush` set eder; flush sırasında reaction yazımlarını kapatır |
| `debate:participant:grace:{id}:{uid}` | String | `participant-grace-seconds` (180) | Kick/leave sonrası grace window; expire → `ParticipantGraceExpirationListener` |
| `debate:deplete:{id}` | String | 300s | Moderator absence depletion timer |
| `presence:*` | Hash/Set | — | CachedPresenceDocument-backed online state; TTL yok, disconnect ile temizlenir |

> Rate limit `ratelimit:{key}:{route}` sayaçları artık gateway'in reactive Redis'inde tutulur; debate-service Redis'inde belgelenmez.

---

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
| `debates` | PK, uq(creator_id, title); max_debaters/max_participants kolonları — `V6__capacity_limits.sql` |
| `debate_participants` | PK, uq(debate_id, user_id), idx(debate_id, status) |
| `votes` | PK, uq(debate_id, voter_id), idx(debate_id, side) |
| `debate_outcomes` | PK, uq(debate_id) |
| `tags` | PK, uq(name) |
| `outbox_events` | PK, idx(created_at) |
| `mvp_votes` | PK, uq(debate_id, voter_id), idx(debate_id, candidate_id), composite FK → debate_participants — `V5__mvp_votes.sql` |
| `clubs` | PK, active(created_at), active(creator_user_id) |
| `club_memberships` | PK, uq(club_id,user_id), idx(club_id,status), idx(club_id,status,role), idx(user_id,status) |
| `debates` | idx(club_id,status,created_at) partial active; max_debaters/max_participants kolonları — `V6__capacity_limits.sql` |

Migration inventory: `V1__enums.sql`, `V2__core.sql`, `V3__outbox_and_tags.sql`, `V4__club_memberships.sql`, `V5__mvp_votes.sql`, `V6__capacity_limits.sql` (V6: debates max_debaters default 20, max participants 200).

---

## 5. Kafka & Event Patterns

### Outbox + Debezium CDC

```
CoreService.save() + OutboxHelper.saveOutbox() — same @Transactional
    → Debezium CDC → Kafka "debate.events" (3 partitions)
    → 5 consumer groups: debate-mongo-sync, debate-cache-sync, debate-websocket-sync, debate-livekit-sync, debate-reaction-sync
```

`moderation.debate.events` topic'ini `debate-moderation-content-sync` consumer group'u tüketir; `ModerationEventConsumer` gelen `DebateContentRemovalRequestedEvent` kaydını `DebateContentActionService` ile uygular. `moderation.events` üzerindeki report-created outbox kayıtları (`DebateReportService`) user-service'e report kaydı götürür.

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

### Presence Flow

`PresenceChannelInterceptor` yalnız SUBSCRIBE komutunda `PresenceService.setOnline()` çağırır; UNSUBSCRIBE no-op'tur ve offline olma yalnız `WebSocketDisconnectEvent` üzerinden `setOffline()` ile gerçekleşir. `PresenceService`'te heartbeat ve @Scheduled temizlik yoktur; bağlantı yaşam döngüsü temizlikleri `PresenceTimerService` (participant grace + depletion timer key'leri) üzerinden ilerler.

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
| Phase 15 — Moderation | Report endpoint'leri, moderation.events outbox, content-action consumer + removal/restore endpoint'leri | ✅ |
| Phase 17 — Capacity & Reactions | max_debaters/max_participants limits, free-form Unicode emoji reactions (Redis-truth), content limits | ✅ |

**1182 test (927 unit + 255 IT)** — 0 failure, 0 error

---

## 7. Güncel Sorunlar

### Race Condition (Kabul edildi)

| Sorun | Koruma |
|-------|--------|
| `castVote` concurrent double vote → 500 | UNIQUE constraint koruyor; WS üzerinden 409 eşlemesi planlanmadı — mevcut davranış REST 500 olarak kalır |
| `join` concurrent duplicate → 500 | UNIQUE constraint koruyor; WS üzerinden 409 eşlemesi planlanmadı — mevcut davranış REST 500 olarak kalır |
