---
name: redis-cache
description: Implement or modify debate-service manual Redis cache lifecycles, Redis OM documents and repositories, presence, vote counts, lazy profile caching, and Redis-first reactions. Use for cache keys, TTL, invalidation, Lua atomicity, or fallback behavior.
---

# Redis Cache

1. Read the root and `debate-service/AGENTS.md`, cache document or DTO, Redis OM repository or template-based service, properties, Lua scripts, consumers, query orchestrator, and tests.
2. Keep cache lifecycle explicit. Never use `@Cacheable` and never treat ordinary cache data as the source of truth.
3. Use existing Redis OM `RedisDocumentRepository` patterns for live debate, live participant, presence, and user-profile documents where applicable.
4. Preserve special flows:
   - ordinary reads: Redis, then MongoDB aggregation on miss;
   - user profile: `UserProfileCacheService` may load from MongoDB;
   - reactions: Redis-first live writes; current code bulk-flushes pending writes only on debate completed, depleted, or cancelled events. Do not assume a periodic scheduler exists.
5. Cache services must not access MongoDB except the documented `UserProfileCacheService` exception.
6. Centralize key names, TTLs, and serialization in existing properties and helpers. Avoid ad hoc prefixes.
7. Use Lua for multi-step atomic mutations and preserve cluster-safe key behavior.
8. Invalidate or update caches from the correct Kafka consumer payload without enrichment reads.
9. Define tests for hits, misses, expiry, invalidation, concurrent mutations, duplicate events, and fallback behavior. Only `test-writer` may modify `src/test`; other roles hand the scenarios to the root agent. Run through `scripts/dev.sh`.
