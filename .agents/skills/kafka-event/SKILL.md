---
name: kafka-event
description: Implement or modify Contraz-API Kafka event records, transactional outbox producers, Debezium CDC routing, consumers, retries, DLT handling, and event enrichment. Use for user.events, debate.events, or profile-picture.events flows.
---

# Kafka Event

1. Read the root and every producing or consuming service `AGENTS.md`, then trace the current event record, mapper, outbox helper, migration, connector config, topic config, consumer, and tests.
2. Preserve the current ownership map:
   - `user.events`: user-service producer; debate-service and file-service consumers.
   - `debate.events`: debate-service producer and domain-specific consumer groups.
   - `profile-picture.events`: file-service producer; user-service consumer group `user-service-pp-sync`.
3. For PostgreSQL-backed writes, save the domain change and outbox row in the same transaction. Let Debezium publish; do not add an application-side Kafka publish path.
4. Serialize events as JSON and use the aggregate identifier as the Kafka key where current routing requires ordering.
5. Enrich the payload with every field consumers need. Debezium consumers must not read MongoDB for enrichment.
6. Do not introduce synchronous inter-service REST calls.
7. Preserve `DefaultErrorHandler` with three retries at two-second intervals followed by DLT recovery.
8. Keep consumer group IDs distinct by side effect and make handlers idempotent.
9. Update producer and consumer contracts together without adding cross-service compile dependencies.
10. Define tests for serialization, enriched payloads, idempotent side effects, retry/DLT behavior, and relevant MongoDB or Redis changes. Only `test-writer` may modify `src/test`; other roles hand the scenarios to the root agent. Run through `scripts/dev.sh`.
