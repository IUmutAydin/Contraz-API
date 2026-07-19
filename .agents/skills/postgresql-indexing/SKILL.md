---
name: postgresql-indexing
description: Analyze and implement PostgreSQL indexes from real repository queries, joins, filters, ordering, constraints, and execution evidence. Use for query-performance or database-index changes.
---

# PostgreSQL Indexing

1. Read the root and service `AGENTS.md`, entity, repository query, migration, and call path.
2. Derive candidate indexes from actual predicates, joins, sort order, uniqueness requirements, and soft-delete conditions.
3. Inspect existing primary keys, unique constraints, and composite indexes before proposing another index.
4. Prefer the smallest index that supports the observed query. Explain column order and write/storage cost.
5. Use partial or covering indexes only when the real workload and PostgreSQL version justify them.
6. Do not infer production selectivity from fixture data. Request or use `EXPLAIN (ANALYZE, BUFFERS)` evidence when the decision depends on it.
7. Apply the change through the appropriate existing Flyway migration unless project policy requires a new version.
8. Do not add dependencies or database extensions without approval.
9. Define affected query and regression tests and hand them to the root agent unless acting as `test-writer`. Validate compilation and tests through `scripts/dev.sh` only.
