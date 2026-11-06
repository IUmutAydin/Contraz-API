---
name: redis-cache
description: Implement or modify debate-service manual Redis cache lifecycles, Redis OM documents and repositories, presence, vote counts, lazy profile caching, and Redis-first reactions. Use for cache keys, TTL, invalidation, Lua atomicity, or fallback behavior.
---

# Redis Cache

## Scope
Only debate-service owns cache keys (api-gateway's `ratelimit:*` keyspace is separate
and must stay untouched from this side). Anchors:

- `debate-service/src/main/java/com/founder/debateservice/service/redis/`
  — `ReactionCacheService.java`, `UserProfileCacheService.java`, `DebateLiveCacheService.java`,
  `DebateParticipantCacheService.java`, `DebateVoteCacheService.java`,
  `DebateMvpVoteCacheService.java`, `PresenceService.java`, `PresenceTimerService.java`,
  `ReactionEmojiValidator.java`, plus `service/redis/cache/` `@Builder` record views
  (`CachedLiveDebate`, `CachedParticipant`, `CachedUserProfile`)
- `repository/redis/` Redis OM — `LiveDebateRedisRepository.java`,
  `LiveParticipantRedisRepository.java`, `PresenceRedisRepository.java`,
  `UserProfileRedisRepository.java` (+ Query variants)
- `config/RedisConfig.java` (RedisTemplate serializer setup + keyspace notification
  enablement), `config/RedisProperties.java`, `config/LuaScriptConfig.java`
- Lua scripts: `debate-service/src/main/resources/scripts/` — `add_reaction.lua`,
  `update_reaction.lua`, `delete_reaction.lua`, `vote_delta.lua`, `mvp_vote_delta.lua`

## Hard rules (root AGENTS.md 9, 10, 24; debate AGENTS.md §Kurallar)

1. **Manual cache only** — `@Cacheable`/`@CachePut`/`@CacheEvict` anywhere is a defect.
2. **Never source of truth**: PG owns written state, Mongo owns flushed content, Redis
   is rebuildable and TTL-bounded.
3. **Cache services must not read MongoDB** (rule 24) — the single exception is
   `UserProfileCacheService.getOrLoad/getOrLoadBatch` lazy-load fallback.
4. Read orchestration: Redis first, then Mongo on miss (`service/query/DebateQueryService.java`).
5. Cache documents live in `document/redis/`: `LiveDebateDocument` (club only
   id/title/banner snapshot), `LiveParticipantDocument`, `CachedPresenceDocument`,
   `CachedUserProfileDocument`; repositories extend
   `com.redis.om.spring.repository.RedisDocumentRepository` (see
   `repository/redis/LiveDebateRedisRepository.java` for the exact two-line interface).
6. RedisTemplate is string-serialized (`RedisConfig` sets String serializers for keys,
   hash keys, values); values are stored as strings/Lua-friendly text.

## Key inventory (AGENTS.md keying + real TTL mechanisms)

| Key pattern | Type | TTL | Owner |
|-------------|------|-----|-------|
| Live debate/participant/user-profile OM keys | Hash | 43200s | Redis OM `@Document(timeToLive = 43200)` — `LiveDebateDocument` (club id/title/banner snapshot), `LiveParticipantDocument` (id `debateId:userId` composite), `CachedUserProfileDocument` |
| `debate:participants:{id}` | ZSet | 43200s (hard-coded `Duration.ofSeconds(43200)`) | `DebateParticipantCacheService` (`addParticipantToSet` userId index, batch `zCard`) |
| `debate:votes:{id}` | Hash | `redis.debate-ttl-seconds` (config-server 43200; Java default 7200), EXPIRE on every write | `DebateVoteCacheService` (`vote_delta.lua` + `redisTemplate.expire`) |
| `debate:mvp-votes:{id}` | Hash | `redis.debate-ttl-seconds` (43200 runtime), EXPIRE on every write | `DebateMvpVoteCacheService` (`mvp_vote_delta.lua`) |
| `debate:reaction:state:{id}` | Hash (field `{argId}:{uid}`) | `redis.debate-ttl-seconds` (43200 runtime), sliding EXPIRE on every mutation | `ReactionCacheService` state (EXPIRE inside add/update/delete Lua) |
| `debate:reactions:{id}` | Hash (field `{argId}:{emoji}`) | `redis.debate-ttl-seconds` (43200 runtime), sliding EXPIRE on every mutation | `ReactionCacheService` counts (per-cell cap `reactions.max-count-cells`) |
| `debate:reactions:sealed:{id}` | String | `redis.debate-ttl-seconds` (43200 runtime), set at finalFlush | `ReactionSyncProcessor.finalFlush` SEAL |
| `debate:deplete:{id}` | String | 300s (`redis.debate-depletion-grace-seconds`) | `PresenceTimerService.startDebateDepletion` + `listener/DebateDepletionListener` |
| `debate:participant:grace:{id}:{uid}` | String | 180s (`redis.participant-grace-seconds`) | `PresenceTimerService.startParticipantGrace` |
| `presence:*` (OM `CachedPresenceDocument`) | Hash | none | `PresenceService` — no TTL and no periodic stale cleanup; presence comes from WebSocket lifecycle only (SUBSCRIBE → set online, disconnect → set offline via `PresenceChannelInterceptor` / `WebSocketDisconnectHandler`); timer keys belong to `PresenceTimerService` |

`ratelimit:{key}:{route}` belongs to api-gateway — never create debate keys there.
TTL sources: `config/RedisProperties.java` defaults (`debateTtlSeconds=7200`,
`debateDepletionGraceSeconds=300`, `participantGraceSeconds=180`); config-server
`configs/debate-service.yml` overrides the runtime value (`redis.debate-ttl-seconds: 43200`,
`redis.debate-depletion-grace-seconds: 300`, `redis.participant-grace-seconds: 180`) and every
Lua `EXPIRE` / `expire()` call reads it; Redis OM document TTLs ship from the
`@Document(timeToLive = 43200)` annotation instead.

## Reaction (Redis-first) contract — the only write-ahead store

Key prefixes fixed in `ReactionCacheService`:
`STATE_KEY_PREFIX = "debate:reaction:state:"`, `COUNTS_KEY_PREFIX = "debate:reactions:"`,
`SEALED_KEY_PREFIX = "debate:reactions:sealed:"`.

`add_reaction.lua` (whole file — the atomicity unit):

```lua
if redis.call('EXISTS', KEYS[3]) == 1 then return -1 end
if redis.call('HEXISTS', KEYS[1], ARGV[1] .. ':' .. ARGV[3]) == 1 then return 0 end
if redis.call('HEXISTS', KEYS[2], ARGV[1] .. ':' .. ARGV[2]) == 0
    and redis.call('HLEN', KEYS[2]) >= tonumber(ARGV[6]) then return 3 end
redis.call('HINCRBY', KEYS[2], ARGV[1] .. ':' .. ARGV[2], 1)
redis.call('HSET', KEYS[1], ARGV[1] .. ':' .. ARGV[3], ARGV[2] .. '|' .. ARGV[4])
redis.call('EXPIRE', KEYS[1], tonumber(ARGV[5]))
redis.call('EXPIRE', KEYS[2], tonumber(ARGV[5]))
return 1
```

Result codes read by `ReactionCacheService`: `0` → `REACTION_ALREADY_EXISTS`,
`-1` → sealed (silent no-op response), `3` → distinct-emoji cell cap (`return 3`
handled quietly), `1` → success + WsPublisher reaction snapshot. Emoji validation happens
pre-Lua in `ReactionEmojiValidator` (ICU4J normalization/validation). Live count reads
use `HGETALL` on the counts hash; own-reaction is satisfied by one `HMGET` round-trip on
the state hash (`myReaction` contract lives in the `mongo-read-query` skill).

Flush path (SEAL → reconcile → cleanup) belongs to `outbox-sync`; don't duplicate it here.

## Profiles (lazy cache pattern)

`UserProfileCacheService`
- `getOrLoad(userId)`: cache hit merges missing fields from
  `repository/mongo/MongoUserProfileRepository` fallback once
  (`profileLoadedFromMongo` flag), miss loads + stores
- `getOrLoadBatch(userIds)`: `findAllById` + fill missing with one Mongo `findByUserIdIn`
- `invalidateProfile` on user lifecycle events; `refreshProfile` partial field updates

This pair is the **only** place a cache service may call MongoDB.

## Adding cache state — checklist

1. New key → prefix + TTL in the owning service class (and `RedisProperties` when
   config-driven); update the AGENTS.md key table through the owning agent.
2. Writes: Lua scripts for multi-key atomic sections (`LuaScriptConfig` exposes
   `RedisScript<Long>` beans); plain template ops for single-key ones.
3. Reads: batch-first (`findAllById`, `zCard`, pipeline multi-reads) — batch helpers in
   `DebateParticipantCacheService` are the model.
4. Timer keys only through `PresenceTimerService` (single constants source).
5. Never let the cache outlive its TTL semantics: presence has no TTL (disconnect-driven
   cleanup), OM document entries 43200s, vote/reaction keys `redis.debate-ttl-seconds`(43200);
   on doubt rebuild the key instead of extending TTL.
6. Tests: `PresenceServiceRedisIT`, `LiveParticipantQueryRepositoryIT`, reaction unit
   suites — see `test-pattern` skill.

## Anchor index (exact paths, `debate-service/src/main/java/com/founder/debateservice/` prefix)

| Item | Path |
|------|------|
| Cache services | `<a>/service/redis/` — `ReactionCacheService.java`, `ReactionEmojiValidator.java`, `UserProfileCacheService.java`, `DebateLiveCacheService.java`, `DebateParticipantCacheService.java`, `DebateVoteCacheService.java`, `DebateMvpVoteCacheService.java`, `PresenceService.java`, `PresenceTimerService.java` |
| Record views | `<a>/service/redis/cache/` — `CachedLiveDebate`, `CachedParticipant`, `CachedUserProfile` (`.java`, `@Builder` records) |
| Redis OM repositories | `<a>/repository/redis/` — `LiveDebateRedisRepository.java`, `LiveParticipantRedisRepository.java`, `PresenceRedisRepository.java`, `UserProfileRedisRepository.java` (+ `Query` variants) |
| Redis OM documents | `<a>/document/redis/` — `LiveDebateDocument.java`, `LiveParticipantDocument.java`, `CachedPresenceDocument.java`, `CachedUserProfileDocument.java` |
| Lua scripts | `debate-service/src/main/resources/scripts/add_reaction.lua`, `update_reaction.lua`, `delete_reaction.lua`, `vote_delta.lua`, `mvp_vote_delta.lua` |
| Redis configs | `<a>/config/RedisConfig.java`, `config/RedisProperties.java`, `config/LuaScriptConfig.java` |
| Read orchestration | `<a>/service/query/DebateQueryService.java` |
| Consumer feeder | `<a>/kafka/consumer/debate/DebateCacheConsumer.java`; club snapshot updater `<a>/service/core/club/ClubSyncService.java` |
| Flush processor | `<a>/service/sync/reaction/ReactionSyncProcessor.java` (SEAL + reconcile phase — see `outbox-sync`) |
| Expiry listeners | `<a>/listener/DebateDepletionListener.java`, `websocket/handler/WebSocketDisconnectHandler.java` |
| Tests | `debate-service/src/test/java/com/founder/debateservice/integration/service/PresenceServiceRedisIT.java`, `integration/repository/LiveParticipantQueryRepositoryIT.java` (+ reaction suites) |

`<a>` = `debate-service/src/main/java/com/founder/debateservice`.

## Common failure modes (reject in review)

- `@Cacheable`-style declarative caching in any service — manual template/Lua operations
  only (rule 10).
- Using cached values as decisions of record (the AGENTS "never source of truth" rule) —
  rebuildable state only; PG remains authoritative for written facts.
- New cache code that touches MongoDB — the single allowed fallback is
  `UserProfileCacheService.getOrLoad/getOrLoadBatch`; review every other cache service
  against rule 24.
- Reserve the `ratelimit:` namespace check before introducing a new prefix — keys
  collisions with the gateway's counters would blend limit counters with debate state.
- Reading Lua return codes unparsed (`add/update/delete` return `0/-1/3/1` — map each
  one explicitly, sealed no-ops must stay silent responses, not exceptions).
- Extending TTLs instead of designing the rebuild path — presence has no TTL (disconnect
  cleanup), OM document entries expire via `@Document(timeToLive = 43200)`, vote/reaction
  keys use `redis.debate-ttl-seconds` (config-server runtime 43200).
- Batching one-by-one `HSET` loops — batch methods like
  `DebateParticipantCacheService` batch `zCard` are the performance signature of the
  codebase.
- Timer keys (`debate:deplete:`, `debate:participant:grace:`) created outside
  `PresenceTimerService` — a single constants source keeps expiry listener wiring sane.
