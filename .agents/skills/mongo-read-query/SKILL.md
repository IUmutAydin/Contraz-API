---
name: mongo-read-query
description: Implement or modify debate-service MongoDB read paths — Redis-first orchestration, MongoTemplate aggregations, cursor pagination, page utilities, and userReaction/myReaction contract. Use for read endpoints or aggregation pipeline changes.
---

# Mongo Read Query

## Read pattern (all debate read endpoints)

```
GET
  → Redis first (live cache / votes / participants / reactions state — see redis-cache)
  → miss or non-live state → MongoTemplate repository (Query / Criteria / Aggregation)
  → MapStruct (DocumentMapper/DebateMapper) → response record
```

Orchestrator: `debate-service/src/main/java/com/founder/debateservice/service/query/DebateQueryService.java`
(`list`, `listParticipated`, `liveDebates`, `detail`, argument/chat pages). It composes:

- `service/redis/*` (DebateLiveCacheService, DebateVoteCacheService,
  DebateParticipantCacheService, DebateMvpVoteCacheService, UserProfileCacheService)
- `service/document/*` for MongoDB aggregation reads (SessionService, ArgumentService,
  ChatService, ParticipantDocumentService, ReactionService + DebateDocumentHelper)
- blocked-user sets from `repository/mongo/SocialRelationMongoRepository.java` before
  querying (`blockedUserIds(requesterId)` → `nin` filters on `creator.userId`).

## Repository anchors (no MongoRepository extension — rule 9)

| Repo (under `repository/mongo/`) | Key methods |
|----------------------------------|-------------|
| `DebateSessionMongoRepository.java` | `findByDebateId` (+ `IncludingDeleted`), `search(creatorId, clubId, status, visibility, format, tags, search, excludeDeleted, blockedCreatorIds, pageable)`, `findByIds(...)` for participated lists, `updateClubSnapshot` |
| `DebateArgumentMongoRepository.java` | **cursor pagination**: `findRecentArguments(debateId, limit)`, `findArgumentsBefore/After(debateId, cursor, limit)`, `findByArgumentIds(debateId, ids)`, soft delete/restore, `updateArgumentContent` |
| `DebateMessageMongoRepository.java` | same cursor pattern for chat |
| `DebateParticipantMongoRepository.java` | batch counts + side aggregation helpers |
| `DebateReactionMongoRepository.java` | final flush aggregation for `debate_reactions` |
| `MongoUserProfileRepository.java` | profile fallback lookups (`findByUserId`, `findByUserIdIn`) |
| `SocialRelationMongoRepository.java` | follow/block edges + blocked id set for requesters |

Every new read is a MongoTemplate method inside the repo class; query building stays in
`Criteria`/`Aggregation` (loading documents and filtering with Java stream/anyMatch is a
defect, rule 18). Search semantics to mirror from `DebateSessionMongoRepository.search`:
regex `i` on title + description, `tags` via `.all(tags)`, enum fields stored as
`String` (`status.name()`), soft delete as `deleted).ne(true)`.

## PageUtils conventions (`debate-service/.../util/PageUtils.java`)

```java
queryPage(MongoTemplate mongoTemplate, Query query, Class<T> clazz, Pageable pageable)
    -> count + find(query.with(pageable)) -> PageImpl

slice(List<T> items, Pageable pageable)
    -> subList page over an already-fetched list
```

- `queryPage` for offset-based list/search endpoints.
- `slice` only for small bounded lists (participants, tag lists).
- Cursor endpoints compose their own page responses from
  `findArgumentsBefore/After` lists — the service decides content ordering
  (oldest → newest ascending after the reverse fix-up).

## Cursor pagination rules

1. Cursor value is the `createdAt` (`Instant`) of the last item; comparisons `lt`/`gt`
   with `limit`, always sorted on `createdAt` (DESC for "before", ASC for "after").
2. `findRecentArguments` / `findArgumentsBefore` reverse the fetched list in memory so
   responses stay oldest → newest ascending (debate-content convention).
3. Always include `"deleted").ne(true)` in user-facing cursor queries.
4. `userReaction` / `myReaction` contract (live rule, AGENTS.md §API notes):
   - REST argument page read fills `myReaction` per requester — single round-trip
     `HMGET` on `debate:reaction:state:{id}` while LIVE;
     `debate_reactions` aggregation fallback after flush.
   - **Every WS broadcast payload and mutation response (POST/PUT argument, moderation
     evidence) leaves `myReaction` null** — subscribers learn their own reaction from
     this REST read only.
5. Live reaction counts: `HGETALL` on `debate:reactions:{id}` (cap-bounded, zero cells
   filtered); flush moves truth to Mongo (`outbox-sync` skill).

## Adding a read endpoint — checklist

1. Serving-store decision: live debate lists → Redis-first
   (`DebateQueryService.liveDebates`); projected debate/argument/chat state → Mongo
   repos; participant/vote/enrichment counts → cache service batch methods.
2. Add/extend the Mongo repo methods; guard aggregation projection style
   (`Aggregation.newAggregation(match(...))`, `Aggregation.newUpdate()` for the club
   snapshot multi-update).
3. Apply blocked-user `nin`, soft-delete filter, and PageUtils paging consistently.
4. Map through `DocumentMapper` (never hand-map records in services).
5. ITs with containers + unit tests for orchestration — see `test-pattern` skill;
   compile via `scripts/dev.sh compile debate-service`.

## Anchor index (exact paths, `debate-service/src/main/java/com/founder/debateservice/`)

| Item | Path |
|------|------|
| Query orchestrator | `<a>/service/query/DebateQueryService.java` |
| Mongo repos | `<a>/repository/mongo/DebateSessionMongoRepository.java`, `DebateArgumentMongoRepository.java`, `DebateMessageMongoRepository.java`, `DebateParticipantMongoRepository.java`, `DebateReactionMongoRepository.java`, `MongoUserProfileRepository.java`, `SocialRelationMongoRepository.java` |
| Document-layer services | `<a>/service/document/` — `SessionService.java`, `ArgumentService.java`, `ChatService.java`, `ParticipantDocumentService.java`, `ReactionService.java`, `DebateDocumentHelper.java` |
| Cache services used | `<a>/service/redis/` — `DebateLiveCacheService.java`, `DebateVoteCacheService.java`, `DebateParticipantCacheService.java`, `DebateMvpVoteCacheService.java`, `UserProfileCacheService.java` |
| Paging | `<a>/util/PageUtils.java` |
| Mappers | `<a>/mapper/document/DocumentMapper.java` (list/detail mapping incl. `myReaction` param) |
| Controllers consuming reads | `<a>/controller/debate/DebateController.java` (list/participated/live/detail/tags), argument/chat controllers |
| Social filter source | `<a>/repository/mongo/SocialRelationMongoRepository.java` (requester blocked-set) |
| Tests | `debate-service/src/test/java/com/founder/debateservice/unit/service/DebateQueryServiceTest.java` (+ repository/query integration ITs) |

Full cursor method chain for reference (`DebateArgumentMongoRepository`):

```
findRecentArguments(debateId, limit)                    DESC + reverse
findArgumentsBefore(debateId, cursor, limit)            createdAt <  cursor, DESC + reverse
findArgumentsAfter(debateId, cursor, limit)             createdAt >  cursor, ASC
```

All three filter `deleted != true` and sort on `createdAt` — copy this trio whenever a
new cursor list is needed.

## Common failure modes (reject in review)

- Filtering Mongo list fields with Java streams after loading (rule 18) — add
  aggregation/existence repos; `DebateSessionMongoRepository.search` shows the
  criteria-building style.
- Reading requester identity tokens in repositories — pass `blockedCreatorIds` sets
  down; the query service resolves them (`SocialRelationMongoRepository`).
- Offset pagination on unbounded content — cursor rules with `createdAt` apply
  (arguments, chat); `PageUtils.queryPage` for bounded search lists only.
- Exposing `myReaction` outside the REST argument read — WS payloads and mutation
  responses keep it null (subscribers self-learn via REST read only).
- Serving live debate data straight from Mongo — live lists route Redis-first
  (`DebateQueryService.liveDebates`), Mongo is the projection fallback.
- Missing `deleted != true` in a user-facing cursor/list query.
- Hand-written record mapping in services — `DocumentMapper` is the only translator.
