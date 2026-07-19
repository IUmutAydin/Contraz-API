---
name: document-design
description: Design or modify debate-service MongoDB documents, embedded items, MongoTemplate repositories, and aggregation pipelines. Use for MongoDB schema, projection, document index, embedding, or document-query changes.
---

# Document Design

1. Read the root `AGENTS.md`, `debate-service/AGENTS.md`, the current document classes, their MongoTemplate repositories, mappers, consumers, and tests.
2. Treat real code as authoritative. Use `docs/debate-core-schema.md` only as supporting context and report any drift.
3. Identify whether the change belongs to a PostgreSQL-synced projection, a Mongo-first aggregate, or a Redis document before editing.
4. Keep MongoDB access behind repository classes using `MongoTemplate` and aggregation pipelines. Never extend `MongoRepository`.
5. Query document list fields with MongoDB operators such as `$elemMatch`, `$filter`, `$map`, `$unwind`, or aggregation expressions. Do not load a document and use Java `stream`, `filter`, or `anyMatch` against its list fields.
6. Preserve the existing package and embedding conventions under `document/debate`, `document/debate/embed`, and `document/user`.
7. Carry all enrichment data in Kafka payloads. Debezium consumers must not read MongoDB to enrich an event.
8. Define indexes only from observed query and sort patterns. Check existing annotated and programmatic indexes first.
9. Use Lombok and `@Builder` consistently with neighboring documents. Match existing ID and timestamp conventions instead of applying a generic template.
10. Define focused repository, mapper, consumer, and integration test scenarios. Only `test-writer` may modify `src/test`; other roles hand the scenarios to the root agent. Run tests only through `scripts/dev.sh`.
