---
name: outbox-sync
description: Implement or review PG-first transactional outbox flows from PostgreSQL through Debezium CDC to Kafka consumers, MongoDB projections, Redis caches, WebSocket broadcasts, or profile synchronization.
---

# Outbox Sync

1. Read the root and affected service `AGENTS.md`, domain service, event mapper and record, `OutboxHelper`, outbox entity and migration, Debezium configuration, consumers, and tests.
2. Use this flow for PostgreSQL-owned writes: domain write plus outbox row in one transaction, Debezium CDC, Kafka topic, independent consumer groups, then MongoDB or Redis projection updates.
3. Use `org.springframework.transaction.annotation.Transactional` on the owning write boundary.
4. Do not publish the same outbox event with `KafkaTemplate`, `@TransactionalEventListener`, or an async application listener.
5. Keep the event payload enriched enough for every consumer. Consumers must not query MongoDB to reconstruct missing event data.
6. Use stable aggregate IDs, event types, payload types, and JSON shapes consistent with existing connector routing.
7. Make downstream handlers idempotent because delivery is at least once.
8. Keep outbox cleanup separate from delivery and preserve the configured retention behavior.
9. Do not use this pattern for Mongo-first Argument or Chat writes, or for Redis-first live Reaction writes before their debate lifecycle event flush.
10. Define tests for transaction coupling, event serialization, consumer side effects, duplicates, and failure handling. Only `test-writer` may modify `src/test`; other roles hand the scenarios to the root agent. Run through `scripts/dev.sh`.
