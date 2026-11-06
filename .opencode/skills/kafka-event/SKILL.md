---
name: kafka-event
description: Implement or modify Contraz-API Kafka event records, transactional outbox producers, Debezium CDC routing, consumers, retries, DLT handling, and event enrichment. Use for user.events, debate.events, or profile-picture.events flows.
---

# Kafka Event

## Topic map (transcribed: root AGENTS.md + per-service `config/TopicConfig.java`)

| Topic | Producer | Consumers (groups) | Error handling |
|-------|----------|--------------------|----------------|
| `user.events` | user-service | debate `kafka/consumer/user/UserEventConsumer.java` (group `user`), file `kafka/consumer/user/UserEventConsumer.java` (`file-user-sync`), notification `.../kafka/consumer/user/UserEventConsumer.java` (`notification-user-sync`) | 3 retry (2s) → DLT |
| `social.events` | user-service | debate `SocialEventConsumer` (`debate-social-sync`), notification `SocialNotificationConsumer` (`notification-social-sync`) | 3 retry (2s) → DLT |
| `club.events` | user-service | debate `ClubEventConsumer` (`debate-club-sync`), file `ClubEventConsumer` (`file-club-sync`), notification `ClubNotificationConsumer` (`notification-club-sync`) | 3 retry (2s) → DLT |
| `debate.events` (3 partitions) | debate-service | self groups `debate-mongo-sync`, `debate-cache-sync`, `debate-websocket-sync`, `debate-livekit-sync`, `debate-reaction-sync` + notification `DebateNotificationConsumer` (`notification-debate-sync`) | 3 retry (2s) → DLT |
| `profile-picture.events` | file-service | user-service `ProfilePictureEventConsumer` (**group `user-file-profile-sync`**) | 3 retry (2s) → DLT |
| `club-banner.events` | file-service | user-service `ClubBannerEventConsumer` (group `user-file-club-sync`) | 3 retry (2s) → DLT |
| `notification.events` | notification-service (self-outbox) | `NotificationWebSocketConsumer` (`notification-websocket-sync`) → user's `/user/queue/notifications` | 3 retry (2s) → DLT |
| `moderation.events` | user-service + debate-service outbox | user `ModerationEventConsumer` (`user-moderation-sync`), notification `ModerationNotificationConsumer` (`notification-moderation-sync`) | 3 retry (2s) → DLT |
| `moderation.debate.events` | user-service | debate moderation consumer | 3 retry (2s) → DLT |
| `moderation.file.events` | user-service | file-service moderation consumer | 3 retry (2s) → DLT |

Topic + `<topic>.DLT` declarations live in each `config/TopicConfig.java`
(3 partitions, `${kafka.topic.replication-factor:1}` replicas).

## Producer pattern — outbox + Debezium ONLY

- Main code never calls `KafkaTemplate` for domain publishes. Publishing =
  **entity save + `<service>/.../kafka/outbox/OutboxHelper.saveOutbox(...)` inside the
  same `@Transactional` (`org.springframework.transaction.annotation`) → Debezium CDC →
  topic** (rules 11, 27; details in the `outbox-sync` skill).
- Helper contract (debate variant, `kafka/outbox/OutboxHelper.java`):

```java
public void saveOutbox(String aggregateId, String aggregateType, EventType eventType, Object payloadObj) {
    outboxEventRepository.save(OutboxEvent.builder()
            .aggregateId(aggregateId)
            .aggregateType(aggregateType)
            .payloadType(eventType.getEventClass().getName())
            .payload(objectMapper.writeValueAsString(payloadObj))
            .build());
}
```

- The user-service variant additionally allocates the outbox UUID, which Debezium
  emits as the `__EventId__` Kafka header; that id stays a header and is **never**
  serialized into the payload (notification-service reads it for inbox idempotency).
- Social outbox uses `aggregateId = "minUserId:maxUserId"` to preserve per-pair order.
- Connectors in `debezium/register-debate-outbox-connector.json`, `register-user-...`,
  `register-file-...`, `register-notification-...`; ops tooling:
  `scripts/deploy-connectors.sh`, `scripts/check-connectors-health.sh`, `scripts/run-cdc-bootstrap.sh`.
- Retention cleanup per service: `OutboxCleanupScheduler` (delete processed > 7 days).

## Consumer pattern

1. `@KafkaListener(topics = "<topic>", groupId = "<group>")` + `@KafkaHandler` typed
   methods per event record; always add a default handler
   (@KafkaHandler(isDefault = true)) that ignores unsupported events
   (`DebateMongoConsumer` is the model).
2. Type header: `__TypeId__` holds the fully-qualified event class name, so inbound
   records must carry producer-side class FQCNs (published JSON deserialized into event
   records per consumer config).
3. **Enrichment rule (rule 23)** — consumers must not read MongoDB/PG to complete a
   payload; producer-side outbox payloads already carry user embeds, titles, banners.
   Cache consumers (`DebateCacheConsumer`) must not touch MongoDB at all (rule 24).
4. Delivery-only flows (`debate-websocket-sync`) push straight through
   `websocket/publisher/WsPublisher` without store writes.
5. Keep `concurrency = 1` on keys where cross-record order matters (reactions,
   websocket, livekit).

## Error handling standard (every consumer)

`config/KafkaConfig.java` per service:

```java
var recoverer = new DeadLetterPublishingRecoverer(kafkaOperations, (record, ex) -> {
    if (record.topic().endsWith(".DLT")) return null;
    return new TopicPartition(record.topic() + ".DLT", record.partition());
});
var errorHandler = new DefaultErrorHandler(recoverer, new FixedBackOff(2000L, 3L));
errorHandler.addNotRetryableExceptions(DeserializationException.class, SerializationException.class);
```

Serialization/deserialization failures skip retries and land in `<topic>.DLT`; a
poison record must not stall the partition — the next good record still commits.

## Tests

- Kafka ITs publish raw `ProducerRecord`s with `__TypeId__` + `__EventId__` headers via
  the `KafkaBaseIT.kafkaTemplate` and assert side effects with Awaitility
  (`notification-service/.../integration/kafka/notification/NotificationKafkaConsumerIT.java`
  — DLT proof `malformedEvent_goesToDeadLetterTopicAndFollowingJoinRequestIsProcessed`).
- Debate counterpart: `kafka/*ConsumerIT` files under
  `debate-service/src/test/java/com/founder/debateservice/integration/kafka/`.
  Naming + container setup rules in the `test-pattern` skill.

## Anchor index (exact paths)

| Item | Path |
|------|------|
| debate event records | `debate-service/src/main/java/com/founder/debateservice/event/` — `argument/`, `chat/`, `debate/`, `moderation/`, `participant/`, `reaction/`, `vote/` |
| debate inbound records | `debate-service/.../kafka/inbound/` — `club/`, `moderation/`, `social/`, `user/` |
| debate consumers | `debate-service/.../kafka/consumer/` — `club/ClubEventConsumer.java`, `debate/{DebateMongoConsumer,DebateCacheConsumer,DebateWebSocketConsumer}.java`, `moderation/ModerationEventConsumer.java`, `reaction/ReactionFlushConsumer.java`, `social/SocialEventConsumer.java`, `user/UserEventConsumer.java`, `voice/DebateVoiceConsumer.java` |
| user-service producers | `user-service/src/main/java/com/founder/userservice/kafka/outbox/OutboxHelper.java`, `OutboxCleanupScheduler.java`; consumers `kafka/consumer/profile/ProfilePictureEventConsumer.java`, `kafka/consumer/club/ClubBannerEventConsumer.java`; inbound `kafka/inbound/{club,profile}/` |
| file-service | `file-service/src/main/java/com/founder/fileservice/kafka/outbox/OutboxHelper.java`; consumers `kafka/consumer/user/UserEventConsumer.java`, `kafka/consumer/club/ClubEventConsumer.java`; inbound `kafka/inbound/{club,profile,user}/` |
| notification-service | `notification-service/src/main/java/com/founder/notificationservice/kafka/consumer/` — `club/ClubNotificationConsumer.java`, `debate/DebateNotificationConsumer.java`, `moderation/ModerationNotificationConsumer.java`, `notification/NotificationWebSocketConsumer.java`, `social/SocialNotificationConsumer.java`, `user/UserEventConsumer.java`; inbound `kafka/inbound/{club,debate,participant,social,user}/` |
| Topic/DLT configs | `<service>/src/main/java/com/founder/<pkg>/config/TopicConfig.java` (user + file + notification + debate K.) and `<service>/.../config/KafkaConfig.java` error handlers |
| Connectors | `debezium/register-user-outbox-connector.json`, `register-debate-outbox-connector.json`, `register-file-outbox-connector.json`, `register-notification-outbox-connector.json` |
| Event bridges | `file-service/.../event/profile/ProfilePictureUploadedEvent.java`, `ProfilePictureDeletedEvent.java`, `event/club/ClubBannerUploadedEvent.java` |

## Common failure modes (reject in review)

- Publishing directly with `KafkaTemplate` in main code — the outbox + Debezium path is
  the only publication route (rules 11/27; `KafkaTemplate` exists for tests).
- Splitting the entity save and `saveOutbox` across transactions or writing an outbox
  row for an event that never touches the aggregate.
- Serializing the technical event id into payloads — Debezium carries it as the
  `__EventId__` header (`user-service/.../kafka/outbox/OutboxHelper.java` allocates it).
- Consumers reading MongoDB/PG to finish an arrived payload (rule 23) — enrich the
  producer event record instead and extend all mappers in one change.
- Missing the default `@KafkaHandler` in `@KafkaListener` classes — unhandled event
  classes must be ignored explicitly, never retried to DLT by accident.
- Removing `DeserializationException/SerializationException` from the not-retryable
  list — poison records must not loop the default 3-retry path.
- Renaming consumer group ids casually — a renamed group re-reads everything from
  offset auto-uncertainty; check ordering/idempotency contracts first.
