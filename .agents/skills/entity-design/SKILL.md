---
name: entity-design
description: Design or modify JPA entities and relationships in user-service, debate-service, or file-service. Use for entity fields, associations, soft deletion, identity, audit fields, or PostgreSQL schema alignment.
---

# Entity Design

1. Read the root and target service `AGENTS.md`, neighboring entities, repositories, migrations, mappers, and tests.
2. Base the design on current code and domain ownership. Do not introduce cross-service entities or foreign keys.
3. Extend the service `BaseEntity` where the domain uses it. Preserve `createdAt`, `updatedAt`, and `deleted` behavior.
4. Use `Integer` IDs with `GenerationType.IDENTITY` unless the existing owned domain proves otherwise.
5. Store cross-service user references as plain `Integer userId` values.
6. Use Lombok and constructor-based application wiring consistently with adjacent code.
7. Set every `@OneToOne` association to `fetch = FetchType.LAZY`. Avoid EAGER fetching.
8. Keep bidirectional associations only when current access patterns require them. Check serialization and N+1 risks.
9. Align nullability, uniqueness, length, enum handling, and indexes with the Flyway schema.
10. Use `org.springframework.transaction.annotation.Transactional` in services that write the entity.
11. Do not add dependencies. Define required tests and hand them to the root agent unless acting as `test-writer`. Verify changes through the relevant `scripts/dev.sh` command.
