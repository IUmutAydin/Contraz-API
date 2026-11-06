---
name: postgresql-indexing
description: Analyze and implement PostgreSQL indexes from real repository queries, joins, filters, ordering, constraints, and execution evidence. Use for query-performance or database-index changes.
---

# PostgreSQL Indexing

## Process

1. **Derive from predicates — not guesses.** Read the real query paths of the tables you
   touch: JPA repositories (`debate-service/.../repository/debate/*.java`,
   `repository/club/`, `user-service/.../repository/{user,club,social,authentication}/`,
   `file-service/.../repository/...`,
   `notification-service/.../repository/notification/NotificationRepository.java`
   keyset queries). Columns appearing in equality filters, range filters (`<`, `>`),
   `ORDER BY`, joins, and `IN (...)` lists decide the index shape.
2. Ship the index as a **new version migration** (rule 17 — applied scripts are never
   retro-edited; details in the `flyway-migration` skill): `CREATE INDEX` /
   `CREATE UNIQUE INDEX` under `<service>/src/main/resources/db/migration/`.
3. Prove the need with `EXPLAIN (ANALYZE, BUFFERS)` on a representative dataset; record
   the before/after plan (English text) in the change summary.
4. Validate: `scripts/dev.sh compile <service>` then ITs (`scripts/dev.sh test-it <service>`)
   — Testcontainers create fresh DBs and apply migrations, so index names/constraints
   must parse on a clean schema.

## Column order rule (composite indexes)

Equality → Range → Sort. `WHERE club_id = ? AND status = ? ORDER BY created_at DESC`
wants `(club_id, status, created_at)` — exactly what debate `V4__club_memberships.sql`
and the partial active debate index implement (`idx` on `debates`).

## Partial indexes (soft-delete and lifecycle predicates)

Template style used across user-service migrations:

```sql
CREATE INDEX idx_clubs_active_created_at
    ON clubs (created_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX idx_follow_relations_follower_active
    ON follow_relations (follower_user_id)
    WHERE deleted = FALSE;
```

Use partials when read paths only see active rows; name them
`idx_<table>_<cols>_active` or keep the existing per-table convention.

## Current debate-service PG index inventory (transcribed from debate-service/AGENTS.md §PG Indexes)

| Tablo | Index |
|-------|-------|
| `debates` | PK, uq(creator_id, title), idx(club_id,status,created_at) partial active |
| `debate_participants` | PK, uq(debate_id, user_id), idx(debate_id, status) |
| `votes` | PK, uq(debate_id, voter_id), idx(debate_id, side) |
| `debate_outcomes` | PK, uq(debate_id) |
| `tags` | PK, uq(name) |
| `outbox_events` | PK, idx(created_at) |
| `clubs` | PK, active(created_at), active(creator_user_id) |
| `club_memberships` | PK, uq(club_id,user_id), idx(club_id,status), idx(club_id,status,role), idx(user_id,status) |

Before extending: re-check the live migrations (`V2__core.sql`, `V4__club_memberships.sql`,
`V5__mvp_votes.sql`, `V6__capacity_limits.sql`) — the AGENTS table is a summary, SQL wins.

## Reference anchors

| Pattern | Anchor |
|---------|--------|
| Composite unique + 3 lookup indexes | `debate-service/.../db/migration/V4__club_memberships.sql` |
| Unique social edges + partials + CHECK | `user-service/.../V3__outbox_and_social.sql` (`uq_follow_relations_users`, `uq_block_relations_users`) |
| Soft-delete partials | `user-service/.../V4__clubs.sql` |
| Outbox monotonic cleanup index | debate `V3__outbox_and_tags.sql` (`idx_outbox_created`) |
| Idempotency unique | `notification-service/.../V1__notification_inbox.sql` (`uq_notifications_event_recipient`) |

## Query shapes to check before adding indexes

- **Keyset cursors** (notifications `before`/`after`) — leading column is the cursor id,
  covering the `ORDER BY id DESC LIMIT n` path.
- **Derived finder names** in JPA repos — translate the method name to predicates and
  confirm coverage.
- **Status triads** — `(club_id, status)`, `(debate_id, status)` extend, don't duplicate.
- **FK cascade children** — tables with `ON DELETE CASCADE` (membership/social) need
  indexes on the child FK columns or parent deletes scan.
- **Constraints double as indexes**: a UNIQUE `(club_id, user_id)` also serves
  point lookups; do not add a redundant index for the same leading columns.

## Anti-patterns

- Indexing columns no query filters or sorts on (JSONB `payload` excepted — that one is
  queried by `->>'field'` in outbox tooling rarely; prefer partial functional checks over
  GIN unless proven).
- Redundant prefix duplicates of an existing composite index.
- Adding indexes as entity `@Table(indexes = ...)` instead of migrations.
- Believing a partial index is picked without an `EXPLAIN` check showing
  `Index Cond` + the `deleted` filter.

## Anchor index (exact paths)

| Item | Path |
|------|------|
| Debate migrations with declarations | `debate-service/src/main/resources/db/migration/V2__core.sql` (table + index base), `V4__club_memberships.sql`, `V5__mvp_votes.sql`, `V6__capacity_limits.sql` |
| User partial-index anchors | `user-service/src/main/resources/db/migration/V3__outbox_and_social.sql`, `V4__clubs.sql` |
| Notification idempotency unique | `notification-service/src/main/resources/db/migration/V1__notification_inbox.sql` |
| Outbox cleanup index | `debate-service/src/main/resources/db/migration/V3__outbox_and_tags.sql`; `file-service/src/main/resources/db/migration/V3__outbox.sql` |
| Query sources to inspect | `debate-service/src/main/java/com/founder/debateservice/repository/debate/` (5 JPA repos), `repository/club/`; `user-service/.../repository/{user,club,social,authentication,profile,oauth,moderation,legal}/`; `file-service/.../repository/{profile,club}/`; `notification-service/.../repository/notification/NotificationRepository.java` + `NotificationSpecifications.java` |
| Keyset consumers | `notification-service/.../controller/notification/NotificationController.java` (`before`/`after`) |

## Common failure modes (reject in review)

- Indexing columns that no read path filters/sorts on, or skipping the
  `EXPLAIN (ANALYZE, BUFFERS)` step for the representative query.
- Wrong composite order (range/sort columns before equality columns) — see the ESR-style
  ordering block; verify with the plan.
- Adding regular indexes where the table's dominant predicate is soft delete or
  lifecycle status — partial indexes (`WHERE deleted = FALSE`) are the established style.
- Redundant single-column duplicates of an existing composite prefix
  (`(club_id, status)` already serves `club_id` lookups).
- Creating indexes via entity-time `@Table(indexes = ...)` annotations instead of
  versioned migrations (rule 17 flow).
- Declaring a UNIQUE without the migration-level name; named constraints keep PG and
  Hibernate aligned for validation.
- Widening live columns without a new `ALTER ... TYPE` migration
  (`V9__widen_user_email.sql` is the pattern).
