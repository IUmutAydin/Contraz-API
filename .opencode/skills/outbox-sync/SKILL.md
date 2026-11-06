---
name: outbox-sync
description: Implement or review PG-first transactional outbox flows from PostgreSQL through Debezium CDC to Kafka consumers driving MongoDB projections, Redis caches, or downstream service sync across all four data services.
---

# Outbox Sync

## Scope
All four PostgreSQL services keep an outbox table and publish **only** through it:

| Service | Outbox entity | Helper + cleanup | Migration | Connector |
|---------|---------------|------------------|-----------|-----------|
| user-service | `user-service/.../entity/outbox/OutboxEvent.java` (+ `EventType` w/ eventClass) | `user-service/.../kafka/outbox/OutboxHelper.java`, `OutboxCleanupScheduler.java` | `V3__outbox_and_social.sql` | `debezium/register-user-outbox-connector.json` |
| debate-service | `debate-service/.../entity/outbox/OutboxEvent.java` (EventType: 26 values, each with eventClass) | `debate-service/.../kafka/outbox/OutboxHelper.java`, `OutboxCleanupScheduler.java` | `V3__outbox_and_tags.sql` | `debezium/register-debate-outbox-connector.json` |
| file-service | `file-service/.../entity/outbox/OutboxEvent.java` (`PROFILE_PICTURE_UPLOADED`, `CLUB_BANNER_UPLOADED`) | `file-service/.../kafka/outbox/OutboxHelper.java`, `scheduler/OutboxCleanupScheduler.java` | `V3__outbox.sql` | `debezium/register-file-outbox-connector.json` |
| notification-service | `notification-service/.../entity/outbox/OutboxEvent.java` | `notification-service/.../kafka/outbox/OutboxHelper.java`, `OutboxCleanupScheduler.java` (7-day purge) | `V2__outbox.sql` | `debezium/register-notification-outbox-connector.json` |

Outbox schema (Debezium EventRouter shape):

```sql
CREATE TABLE outbox_events (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    aggregateid VARCHAR(255) NOT NULL,
    aggregatetype VARCHAR(255) NOT NULL DEFAULT 'debate',
    payload_type VARCHAR(255) NOT NULL,
    payload JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
```

(Table names/columns differ slightly per service — copy the live migration of the
target service, not this snippet.)

## Canonical write flow

```
Service.save(entity)
    + outboxHelper.saveOutbox(aggregateId, aggregateType, eventType, payloadRecord)
    [SAME @Transactional — org.springframework.transaction.annotation.Transactional]
        → Debezium EventRouter reads the CDC stream of the publication
        → topic `<aggregateType>.events`  (__EventId__ = outbox UUID as Kafka header)
        → consumer group projects into MongoDB / Redis / PG / WebSocket
```

- Helper signatures: `saveOutbox(String aggregateId, String aggregateType, EventType
  eventType, Object payloadObj)`; payload JSON-serialized; the user-service variant
  generates the outbox UUID itself (emitted later as `__EventId__`).
- `payloadType = eventType.getEventClass().getName()` — consumers deserialize by the
  `__TypeId__` header the router emits.
- Social ordering key: `aggregateId = "minUserId:maxUserId"`.
- **Never**: `KafkaTemplate` publishes in main code, splitting entity save and outbox
  save into two transactions, or outbox rows without an accompanying entity mutation.
- Debezium ops: `scripts/deploy-connectors.sh`, `scripts/check-connectors-health.sh`,
  `scripts/run-cdc-bootstrap.sh`, `scripts/prepare-outbox-publications.sh`; developer
  flow doc `docs/operations/debezium/DEBEZIUM.md`.

## Projection recipe table (per consumer)

| Service | Consumer | Group | Projection work |
|---------|----------|-------|-----------------|
| debate | `kafka/consumer/debate/DebateMongoConsumer.java` | `debate-mongo-sync` | `DocumentMapper` → `DebateSessionMongoRepository` (events pre-embed users) |
| debate | `DebateCacheConsumer.java` | `debate-cache-sync` | `CacheMapper` → Redis live cache; **no MongoDB** |
| debate | `DebateWebSocketConsumer.java` | `debate-websocket-sync` | `WsMapper` → `WsPublisher` broadcast |
| debate | `DebateVoiceConsumer.java` | `debate-livekit-sync` | LiveKit room lifecycle |
| debate | `kafka/consumer/reaction/ReactionFlushConsumer.java` | `debate-reaction-sync` | lifecycle final flush |
| debate | `ClubEventConsumer.java` | `debate-club-sync` | `service/core/club/ClubSyncService` (local PG) + Mongo/Redis id-title-banner snapshots |
| debate | `UserEventConsumer.java`, `SocialEventConsumer.java` | `user`, `debate-social-sync` | `service/sync/user/UserProfileSyncService`, `service/sync/social/SocialRelationSyncService` |
| file | `kafka/consumer/user/UserEventConsumer.java` | `file-user-sync` | metadata cleanup on user lifecycle |
| file | `kafka/consumer/club/ClubEventConsumer.java` | `file-club-sync` | `ClubMembershipAccess` local projection |
| notification | `kafka/consumer/{user,social,club,debate,moderation}/*` | `notification-*-sync` | inbox rows (idempotent via `source_event_id`) |

## Reaction — the Redis-first exception

1. LIVE reaction writes never touch PG/outbox: `ReactionCacheService` Lua scripts keep
   state/counts hashes (`redis-cache` skill).
2. Terminal lifecycle events on `debate.events` (`DebateCompletedEvent`,
   `DebateDepletedEvent`, `DebateCancelledEvent`) are picked by
   `ReactionFlushConsumer` → `service/sync/reaction/ReactionSyncProcessor.finalFlush(debateId)`.
3. `finalFlush` SEALs the debate (`debate:reactions:sealed:{id}`) then reconciles Redis
   truth into `debate_reactions` and cleans the reaction keys.
4. Late PURE-Redis writes made before SEAL are still honored; after SEAL every write
   returns a silent no-op code instead of erroring.

## Checklist for a new event

1. Producer record in `event/<domain>/` + `EventType` entry with its `eventClass`.
2. All data consumers need is inside the payload (rule 23): names, urls, titles.
3. Consumer group named `<service>-<domain>-sync` (debate internal groups keep their
   existing names); default ignore handler for unrelated events.
4. Error handling = the standard `DefaultErrorHandler(recoverer, FixedBackOff(2000L, 3L))`
   from `kafka-event` skill; no per-consumer overrides.
5. Idempotent projections: guard by business key / `__EventId__` when the target accepts
   duplicates (notification inbox uses `uq_notifications_event_recipient`).
6. IT per consumer over `KafkaBaseIT` + Awaitility — see `test-pattern`.

## Anchor index (exact paths)

| Item | Path |
|------|------|
| user-service outbox | `user-service/src/main/java/com/founder/userservice/kafka/outbox/OutboxHelper.java`, `OutboxCleanupScheduler.java`; `entity/outbox/OutboxEvent.java`, `EventType.java`; `repository/outbox/` |
| debate outbox | `debate-service/src/main/java/com/founder/debateservice/kafka/outbox/OutboxHelper.java`, `OutboxCleanupScheduler.java`; `entity/outbox/OutboxEvent.java`, `EventType.java` |
| file outbox | `file-service/src/main/java/com/founder/fileservice/kafka/outbox/OutboxHelper.java`, `scheduler/OutboxCleanupScheduler.java`; `entity/outbox/` |
| notification outbox | `notification-service/src/main/java/com/founder/notificationservice/kafka/outbox/OutboxHelper.java`, `OutboxCleanupScheduler.java`; `entity/outbox/` |
| debate processors | `debate-service/.../service/sync/reaction/{ReactionKey,StateEntry,ReactionState,ReactionSyncProcessor,...}.java`; `service/sync/user/UserProfileSyncService.java`; `service/sync/social/SocialRelationSyncService.java`; `service/core/club/ClubSyncService.java` |
| Connectors | `debezium/register-debate-outbox-connector.json`, `register-user-outbox-connector.json`, `register-file-outbox-connector.json`, `register-notification-outbox-connector.json` |
| Ops scripts | `scripts/deploy-connectors.sh`, `scripts/check-connectors-health.sh`, `scripts/run-cdc-bootstrap.sh`, `scripts/prepare-outbox-publications.sh` |
| Reference docs | `docs/operations/debezium/DEBEZIUM.md` |
| Consumer groups (debate) | `debate-mongo-sync`, `debate-cache-sync`, `debate-websocket-sync`, `debate-livekit-sync`, `debate-reaction-sync`, `debate-social-sync` (`SocialEventConsumer`), `debate-club-sync` (`ClubEventConsumer`), `user` (`UserEventConsumer`) |

## Common failure modes (reject in review)

- Missing the same-transaction guarantee: entity save and outbox save must commit
  together (`@Transactional` from `org.springframework.transaction.annotation`).
- Publishing business events with `KafkaTemplate` in production code (test doubles
  excluded — `config/TestKafkaConfig` vs `RealKafkaConfig`).
- Wrong `aggregateType` (no route) or renamed aggregate ids — the Debezium router
  writes topics purely from `aggregatetype`; a typo silently drops events.
- Non-idempotent projections (insert w/o business key guard) — at-least-once delivery
  makes duplicates normal.
- `payloadType` ≠ inbound event class FQCN — the `__TypeId__` pipeline depends on it
  (`payloadType = eventType.getEventClass().getName()`).
- Cache consumers touching MongoDB (rule 24) — only the profile-cache lazy fallback
  exception (`UserProfileCacheService`) may, and outbox consumers never enrich payloads
  with Mongo reads (rule 23).
- Forgetting the retention scheduler when adding a new producer service — every outbox
  table ships with an `OutboxCleanupScheduler` (7-day retention).
- Reaction writes implemented as PG-first rows — LIVE reactions are Redis-first with
  finalFlush reconciliation, per the skill's exception section.
