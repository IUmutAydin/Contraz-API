---
name: flyway-migration
description: Align PostgreSQL Flyway migrations with current JPA entities and query requirements. Use for table, column, enum, constraint, seed, or index schema changes in user-service, debate-service, or file-service.
---

# Flyway Migration

1. Read the root and target service `AGENTS.md`, all existing migrations in version order, affected entities, repositories, and configuration.
2. Treat current project policy as authoritative: edit the existing appropriate migration unless a new version is genuinely required by the requested evolution.
3. Do not create a new migration merely because a schema file changed.
4. Preserve service database isolation. Never create a foreign key to another service database.
5. Align SQL types, nullability, defaults, identity, enum types, unique constraints, foreign keys, soft-delete fields, and indexes with real code.
6. Make statements deterministic and consistent with neighboring migrations. Add seed data only when explicitly requested or required by current bootstrap behavior.
7. Check whether an index already exists or is covered by another composite index before adding it.
8. Do not run destructive Flyway clean operations unless explicitly requested.
9. Define relevant schema and regression tests and hand them to the root agent unless acting as `test-writer`. Validate with `scripts/dev.sh compile <service>` and relevant tests. Do not invoke Maven directly.
