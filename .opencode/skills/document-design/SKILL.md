---
name: document-design
description: Design or modify debate-service MongoDB documents, embedded items, MongoTemplate repositories, and aggregation pipelines. Use for MongoDB schema, projection, document index, embedding, or document-query changes.
---

# Document Design

## Scope
debate-service only (`com.founder.debateservice`). This is the only service with MongoDB.

Read before editing — real code is authoritative:
1. Root `AGENTS.md` (rules 9, 18, 23, 24)
2. `debate-service/AGENTS.md` (§MongoDB Documents inventory, data flow patterns)
3. The document classes and repositories themselves under
   `debate-service/src/main/java/com/founder/debateservice/document/` and
   `debate-service/src/main/java/com/founder/debateservice/repository/mongo/`

Never design from assumptions or stale docs. `docs/debate-core-schema.md` does not
exist and must not be referenced anywhere.

## Layer decision table

| Layer | Store class | Role |
|-------|-------------|------|
| PG-sync projection | `document/debate/DebateSessionDocument.java`, `DebateParticipantDocument.java` | Event-sourced projection of the PostgreSQL write path |
| Mongo-first | `document/debate/DebateArgumentDocument.java`, `DebateMessageDocument.java` | Written directly by `service/document/` (no PG counterpart) |
| Flush projection | `document/debate/DebateReactionDocument.java` | Reconciled from Redis truth at debate lifecycle flush |
| Redis cache documents | `document/redis/LiveDebateDocument.java`, `document/redis/LiveParticipantDocument.java`, `document/redis/CachedPresenceDocument.java`, `document/redis/CachedUserProfileDocument.java` | Redis OM read models — see `redis-cache` skill |
| User/social projection | `document/user/UserProfileDocument.java`; `document/social/FollowRelationDocument.java`, `document/social/BlockRelationDocument.java` | `user.events` / `social.events` consumer projections |

Do not invent a fourth layer. If a change does not fit, re-decide the layer first.

## Hard rules

1. **MongoTemplate only** (root rule 9): every collection access goes through a
   `repository/mongo/*` wrapper class over `MongoTemplate`. Never extend
   `MongoRepository`; never expose MongoTemplate outside repository classes.
   The minimal wrapper shape is `repository/mongo/DebateSessionMongoRepository.java` —
   `@Repository` + constructor-injected `MongoTemplate`, methods only.
2. **No Java stream/filter/anyMatch over document list fields** (rule 18): for
   membership/existence checks add an `exists(...)` repository method or use aggregation
   operators (`$match`, `$elemMatch`, `$filter`, `$map`, `$unwind`). Loading a document
   and iterating its `List<T>` in service code is a defect, not a shortcut.
3. **Consumers must not enrich events from MongoDB** (rule 23): producer-side payload
   carries user embeds, titles, banner refs. `DebateMongoConsumer` maps events straight
   through `mapper/document/DocumentMapper.java`. Adding a field therefore means:
   producer event record → outbox payload → inbound event record → mapper → document.
4. **Embedded documents**: plain Lombok classes with **no** `@Document` and **no** `@Id`,
   living in `document/debate/embed/` (`UserEmbed`, `SessionEmbed`, `ClubEmbed`,
   `ParticipantItem`, `ArgumentItem`, `MessageItem`, `ReactionItem`).
5. **Top-level documents**: `@Document(collection = "...")`, `String` Mongo id
   (`org.springframework.data.annotation.Id`) plus the business key (`debateId`,
   `argumentId`, `userId`), `@CreatedDate`/`@LastModifiedDate` auditing enabled by
   `config/MongoConfig.java`.
6. **Minimal-snapshot rule** for cross-context embeds: `document/debate/embed/ClubEmbed.java`
   holds only `clubId`, `title`, `bannerRef` (id/title/banner). Club description, rules,
   visibility, deletion state never enter debate documents or Redis cache snapshots
   (debate AGENTS.md "Club read model").
7. Lombok `@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor` for
   top-level documents; `@Builder.Default` `new ArrayList<>()` for list fields.
8. Soft-delete projection: `deleted` boolean is mirrored in projected documents
   (`DebateSessionDocument.deleted`); queries filter `deleted = ne(true)`.

## Collections and index inventory (transcribe current values — debate-service/AGENTS.md §MongoDB Documents)

| Document | Collection | Key | Indexes |
|----------|-----------|-----|---------|
| DebateSessionDocument | `debate_sessions` | debateId (unique) | status+visibility+createdAt, creator.userId, tags+status, club.clubId+status+createdAt |
| DebateArgumentDocument | `debate_arguments` | session.debateId + argumentId | userId, debateId+argumentId |
| DebateMessageDocument | `debate_messages` | session.debateId + messageId | userId, debateId+messageId |
| DebateReactionDocument | `debate_reactions` | session.debateId + argumentId + user.userId | userId, debateId+argId+userId |
| UserProfileDocument | `user_profiles` | userId (unique) | — |

The debate-session declarations are concrete:

```java
@Document(collection = "debate_sessions")
@CompoundIndex(name = "idx_status_visibility_createdAt", def = "{'status': 1, 'visibility': 1, 'createdAt': -1}")
@CompoundIndex(name = "idx_creator_userId", def = "{'creator.userId': 1}")
@CompoundIndex(name = "idx_tags_status", def = "{'tags': 1, 'status': 1}")
@CompoundIndex(name = "idx_club_status_createdAt", def = "{'club.clubId': 1, 'status': 1, 'createdAt': -1}")
public class DebateSessionDocument {
```

Rules for index work:
- Annotation-defined only (`@Indexed(unique = true)` on `debateId`, `@TextIndexed` on
  title/description); dot notation for embed fields (`creator.userId`, `club.clubId`);
  name convention `idx_<fields>`; add an index only after a real query path exists in a
  repository or a subscription-guard method (e.g. `DebateDocumentHelper.ensureReadAccess`).

## Repository + paging conventions

- `util/PageUtils.java` — two static helpers only: `queryPage(mongoTemplate, query, clazz,
  pageable)` (count + slice) and `slice(items, pageable)` (in-memory). All bar-rooted
  paged repos must go through them (see `mongo-read-query` skill for read orchestration).
- `repository/mongo/DebateArgumentMongoRepository.java` shows the cursor trio:
  `findRecentArguments(debateId, limit)`, `findArgumentsBefore/After(debateId, cursor, limit)`.
- Updates use `mongoTemplate.updateFirst(..., Update.set(...), clazz)`; multi-update for
  club snapshots (`updateClubSnapshot` uses `Aggregation.newUpdate()`).

## Event → document flows (reference consumers)

| Consumer (group) | Deliverable |
|------------------|-------------|
| `kafka/consumer/debate/DebateMongoConsumer.java` (`debate-mongo-sync`) | `DebateSessionDocument` + participant items from enriched lifecycle events |
| `kafka/consumer/debate/DebateCacheConsumer.java` (`debate-cache-sync`) → `mapper/cache/CacheMapper.java` → `service/redis/DebateLiveCacheService.java` | Redis only, zero MongoDB access |
| `kafka/consumer/club/ClubEventConsumer.java` (`debate-club-sync`) | `service/core/club/ClubSyncService` PG projection + `SessionService` + `DebateLiveCacheService` id/title/banner snapshots |
| `kafka/consumer/social/SocialEventConsumer.java`, `kafka/consumer/user/UserEventConsumer.java` | `document/social/*` edges, `document/user/UserProfileDocument` (+ anonimization on deactivation) |
| `kafka/consumer/reaction/ReactionFlushConsumer.java` → `service/sync/reaction/ReactionSyncProcessor.java` | final `debate_reactions` reconciliation |

## Workflow + tests

1. Decide the layer from the table; copy Lombok/annotation style from the closest
   existing document.
2. Repos: wrap only; aggregation pipelines inside repository classes.
3. Update the collections/index inventory in `debate-service/AGENTS.md` via the owning
   agent — skills mirror it, never diverge from it.
4. Repository changes get integration tests (MongoTestContainer) and service unit tests;
   scenario style and run commands are in the `test-pattern` skill; builds via
   `scripts/dev.sh compile debate-service`.

## Anchor index (exact paths, `debate-service/src/main/java/com/founder/debateservice/` prefix)

| Item | Path |
|------|------|
| PG-sync projection documents | `<a>/document/debate/DebateSessionDocument.java`, `DebateParticipantDocument.java` |
| Mongo-first documents | `<a>/document/debate/DebateArgumentDocument.java`, `DebateMessageDocument.java` |
| Flush projection | `<a>/document/debate/DebateReactionDocument.java` |
| Embeds | `<a>/document/debate/embed/` — `ArgumentItem`, `ClubEmbed`, `MessageItem`, `ParticipantItem`, `ReactionItem`, `SessionEmbed`, `UserEmbed` (`.java`) |
| Redis cache documents | `<a>/document/redis/` — `LiveDebateDocument`, `LiveParticipantDocument`, `CachedPresenceDocument`, `CachedUserProfileDocument` (`.java`) |
| Social/user projections | `<a>/document/social/FollowRelationDocument.java`, `BlockRelationDocument.java`; `<a>/document/user/UserProfileDocument.java` |
| Mongo repos | `<a>/repository/mongo/` — `DebateSessionMongoRepository`, `DebateParticipantMongoRepository`, `DebateArgumentMongoRepository`, `DebateMessageMongoRepository`, `DebateReactionMongoRepository`, `MongoUserProfileRepository`, `SocialRelationMongoRepository` (`.java`) |
| Redis OM repos | `<a>/repository/redis/` — `LiveDebateRedisRepository`, `LiveDebateQueryRepository`, `LiveParticipantRedisRepository`, `LiveParticipantQueryRepository`, `PresenceRedisRepository`, `UserProfileRedisRepository` (`.java`) |
| Consumer of this layer | `<a>/kafka/consumer/debate/DebateMongoConsumer.java`; cache counterpart `DebateCacheConsumer.java` |
| Paging utility | `<a>/util/PageUtils.java` |
| Auditing config | `<a>/config/MongoConfig.java` |
| Sync processors | `<a>/service/sync/reaction/ReactionSyncProcessor.java`, `service/sync/user/UserProfileSyncService.java`, `service/sync/social/SocialRelationSyncService.java` |

`<a>` = `debate-service/src/main/java/com/founder/debateservice`.

## Common failure modes (reject in review)

- Marking an embedded class with `@Document`/`@Id` — embeds are plain Lombok types in
  `document/debate/embed/`, without any Mongo mapping annotation.
- Loading a document and filtering its list fields with Java `stream()`, `filter()`,
  `anyMatch()` — replace with `exists(...)` repository methods or aggregation operators
  (rule 18; the debate `DebateMongoConsumer` pipeline is the style to copy).
- Reading MongoDB inside cache-bound consumers (`DebateCacheConsumer`,
  `ClubEventConsumer` Redis path) — cache independence (rule 24); the projection duty
  falls to Mongo sync groups only.
- Copying full Club profile fields into `ClubEmbed` or `LiveDebateDocument` — the
  read-model contract is id/title/banner only.
- Adding `@CompoundIndex` entries without a real query, or changing index names/defs
  while skipping the AGENTS.md inventory update.
- Replacing `@CreatedDate/@LastModifiedDate` with hand-set fields in repository saves —
  entity audit paths exist (`config/MongoConfig.java`).
- Extending `MongoRepository` in any document repo — MongoTemplate wrappers only (rule 9).
