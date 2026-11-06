---
name: flyway-migration
description: Align PostgreSQL Flyway migrations with current JPA entities and query requirements. Use for table, column, enum, constraint, seed, or index schema changes in user-service, debate-service, file-service, or notification-service.
---

# Flyway Migration

## Version directories (verified counts)

| Service | Directory | Versions |
|---------|-----------|----------|
| debate-service | `debate-service/src/main/resources/db/migration/` | V1 `V1__enums.sql`, V2 `V2__core.sql`, V3 `V3__outbox_and_tags.sql`, V4 `V4__club_memberships.sql`, V5 `V5__mvp_votes.sql`, V6 `V6__capacity_limits.sql` |
| user-service | `user-service/src/main/resources/db/migration/` | V1 `V1__identity_and_users.sql`, V2 `V2__profile_and_tokens.sql`, V3 `V3__outbox_and_social.sql`, V4 `V4__clubs.sql`, V5 `V5__moderation.sql`, V6 `V6__oauth_identities.sql`, V7 `V7__oauth_revocation_jobs.sql`, V8 `V8__legal_acceptances.sql`, V9 `V9__widen_user_email.sql` |
| file-service | `file-service/src/main/resources/db/migration/` | V1 `V1__profile_picture_metadata.sql`, V2 `V2__club_banner_and_access.sql`, V3 `V3__outbox.sql` |
| notification-service | `notification-service/src/main/resources/db/migration/` | V1 `V1__notification_inbox.sql`, V2 `V2__outbox.sql` |

## Core rules

1. **Naming**: `V<n>__snake_case_description.sql` (double underscore). Add the next
   integer. Existing names are the style template (multi-concern migrations use
   `__and_`).
2. **Rule 17 — never retro-edit applied migrations.** Schema changes on existing tables
   go into a **new** version migration (the exact reframing of root rule 17: "Şema
   değişiklikleri için gerektiğinde yeni version migration oluştur; uygulanmış
   migration'ları geriye dönük düzenleme"). Editing an applied script breaks checksum
   history on every environment. The only editing window is pre-release: a migration
   already committed on this working branch but not applied anywhere shared may still
   be adjusted before its first deploy.
3. Entity ↔ migration sync: services run with schema validation, so columns, PG enum
   types, FK names, and constraint names must equal the entity annotations
   (`fk_club_memberships_club`, `uq_club_memberships_club_user`,
   `uq_notifications_event_recipient` are named in both places).
4. PG native enums are declared once in the earliest needing migration
   (`CREATE TYPE debate_status AS ENUM (...)` in debate `V1__enums.sql`); later
   migrations use `columnDefinition` names only. Extending enum values needs a new
   migration with conditional SQL — never rewrite `V1`.
5. Outbox migrations ship with the Debezium publication in the same script:
   `CREATE PUBLICATION dbz_<service>_outbox_pub FOR TABLE outbox_events;`
   (debate V3, user V3, file V3; notification V2 uses the shared outbox schema — copy
   the live file, not older AGENTS.md snippets).
6. Seed data uses `ON CONFLICT DO NOTHING` idempotency (debate `V3__outbox_and_tags.sql`
   24-row tag seed).
7. No schema drift from test-only hacks; migrations are production artifacts.

## Reference scripts by concern

| Concern | Anchor |
|---------|--------|
| New table + composite UNIQUE + list indexes | `debate-service/.../V4__club_memberships.sql` — `CONSTRAINT uq_club_memberships_club_user UNIQUE (club_id, user_id)` + `(club_id, status)`, `(club_id, status, role)`, `(user_id, status)` |
| Soft-delete partial indexes | `user-service/.../V4__clubs.sql` — `idx_clubs_active_created_at ... WHERE deleted = FALSE`; `V3__outbox_and_social.sql` follow/block partials + `CHECK (follower_user_id <> followed_user_id)` |
| Live type widening | `user-service/.../V9__widen_user_email.sql` — `ALTER TABLE users ALTER COLUMN email TYPE VARCHAR(254);` |
| Enum + audit skeleton | `debate-service/.../V1__enums.sql`, `V2__core.sql` |
| Capacity ALTER | `debate-service/.../V6__capacity_limits.sql` |
| Outbox + publication | debate V3 / user V3 / file `V3__outbox.sql` / notification `V2__outbox.sql` |
| Local projection shadow | debate V4 mirrors user-service V4 membership shape without cross-service FKs |

Index-only changes: use the `postgresql-indexing` skill for predicate analysis and the
index inventory table.

## Validation and operations

- Buffer only through build/test:
  - `scripts/dev.sh compile <service>` (syntax/config check), then
  - `scripts/dev.sh test <service>` — Testcontainers run migrations on fresh DBs, so
    ITs are the real validator; `KafkaBaseIT`/`BaseIT` truncate tables by name, so new
    tables must be added to those cleanups through the test owner.
- `flyway:clean` / `flyway:migrate` are **human-run local dev operations only**
  (`cd <service> && ./mvnw.cmd flyway:clean flyway:migrate`). Agents must not execute
  them, must not touch `flyway_schema_history`, and must never try to re-run/repair
  environments from code.
- A checksum mismatch is fixed by a new migration, never by editing the old one.

## Anchor index (exact paths)

| Service | Directory |
|---------|-----------|
| debate | `debate-service/src/main/resources/db/migration/` — `V1__enums.sql`, `V2__core.sql`, `V3__outbox_and_tags.sql`, `V4__club_memberships.sql`, `V5__mvp_votes.sql`, `V6__capacity_limits.sql` |
| user | `user-service/src/main/resources/db/migration/` — `V1__identity_and_users.sql`, `V2__profile_and_tokens.sql`, `V3__outbox_and_social.sql`, `V4__clubs.sql`, `V5__moderation.sql`, `V6__oauth_identities.sql`, `V7__oauth_revocation_jobs.sql`, `V8__legal_acceptances.sql`, `V9__widen_user_email.sql` |
| file | `file-service/src/main/resources/db/migration/` — `V1__profile_picture_metadata.sql`, `V2__club_banner_and_access.sql`, `V3__outbox.sql` |
| notification | `notification-service/src/main/resources/db/migration/` — `V1__notification_inbox.sql`, `V2__outbox.sql` |

Reference fragment (composite + list indexes, debate `V4__club_memberships.sql`):

```sql
CREATE TABLE club_memberships (
    membership_id SERIAL PRIMARY KEY,
    club_id INTEGER NOT NULL,
    user_id INTEGER NOT NULL,
    role club_membership_role NOT NULL,
    status club_membership_status NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_club_memberships_club_user UNIQUE (club_id, user_id)
);

CREATE INDEX idx_club_memberships_club_status
    ON club_memberships (club_id, status);

CREATE INDEX idx_club_memberships_club_status_role
    ON club_memberships (club_id, status, role);

CREATE INDEX idx_club_memberships_user_status
    ON club_memberships (user_id, status);
```

Dev reset reference (human-executed from monorepo root, `docker-compose.infra.yaml`):
`docker compose -f docker-compose.infra.yaml up -d postgres-user postgres-debate postgres-shared ...`
then per-service `./mvnw.cmd flyway:clean flyway:migrate` — agents read, humans run.

## Common failure modes (reject in review)

- Editing an already-applied migration and shipping the checksum break to every clone
  (rule 17) — new version migration, always.
- Re-declaring or shrinking PG enum types in a later migration instead of conditional
  `ALTER TYPE ... ADD VALUE` guarded SQL.
- Forgetting the `CREATE PUBLICATION` step in new outbox migrations — Debezium has
  nothing to read without it (debate V3 / user V3 / file V3 / notification V2).
- Seeding rows without `ON CONFLICT DO NOTHING` — re-run environments must stay
  idempotent.
- Single underscore in the filename (`V4_club...`) — Flyway parses the
  `__` separator.
- Renaming an applied migration file in a later branch.
- Agents running `flyway:clean`/`flyway:migrate` themselves — these operations stay
  human-run.
- Adding tables without extending `BaseIT`/`KafkaBaseIT` truncate lists is a
  test-owner decision; treat tracking as part of the schema change.
