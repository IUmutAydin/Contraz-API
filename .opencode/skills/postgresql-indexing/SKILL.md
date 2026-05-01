---
name: postgresql-indexing
description: Propose and apply PostgreSQL indexes via Flyway migrations
---

## When to use

When a new table has been created (or an existing table needs optimization) and indexing decisions need to be made. This skill guides the agent to **propose** indexes, get user approval, and generate a Flyway migration.

## Workflow

### 1. Analyze the table

Read the target table's migration file or entity class. Identify:

- **Primary key** — already indexed, skip
- **Foreign key columns** — candidates for B-tree indexes (join/filter performance)
- **UNIQUE constraint columns** — already indexed by the constraint, skip
- **Columns used in WHERE clauses** — status, deleted, boolean flags, date ranges
- **Columns used in ORDER BY** — created_at, scheduled_at, etc.
- **Columns used together in queries** — candidates for composite indexes
- **JSONB columns** — candidates for GIN indexes
- **Text search columns** — candidates for GIN + pg_trgm

### 2. Propose indexes to the user

Present a numbered list of candidate indexes with a brief reason for each. Group them by type.

Example:

```
Tablo: debates

Önerilen indexler:

FK / Join:
  1. idx_debates_creator_id — creator_id (FK) — kullanıcının debate'larını listeleme
  2. idx_debates_topic_id — topic_id (FK) — konu bazlı filtreleme

Filtreleme:
  3. idx_debates_status_active — status WHERE deleted = false — aktif debate listesi
  4. idx_debates_scheduled — scheduled_at WHERE status = 'SCHEDULED' AND deleted = false — planlanmış debate'lar

Sıralama:
  5. idx_debates_created_desc — created_at DESC WHERE deleted = false — son eklenenler

Hangilerini ekleyelim? (numara veya "hepsi" veya "hiçbiri")
```

### 3. Wait for user decision

Do NOT create any index without user approval. The user may:
- Accept all
- Accept specific ones by number
- Reject all
- Suggest different ones

### 4. Generate Flyway migration

After approval, create a migration file:

**Location:** `src/main/resources/db/migration/V<next_version>__add_indexes_<table_name>.sql`

**Naming:** `V<next>__add_indexes_<table>.sql` — one migration per table group, or `V<next>__add_indexes.sql` for multiple tables.

### Syntax Reference

```sql
-- B-tree (default)
CREATE INDEX IF NOT EXISTS idx_table_column ON table(column);

-- Composite B-tree
CREATE INDEX IF NOT EXISTS idx_table_col1_col2 ON table(col1, col2);

-- Partial index (WHERE clause)
CREATE INDEX IF NOT EXISTS idx_table_status_active
    ON table(status) WHERE deleted = false;

-- Unique index
CREATE UNIQUE INDEX IF NOT EXISTS idx_table_column ON table(column);

-- GIN index for JSONB
CREATE INDEX IF NOT EXISTS idx_table_payload
    ON table USING gin(payload);

-- GIN trigram for text search (requires pg_trgm extension)
CREATE INDEX IF NOT EXISTS idx_table_name_trgm
    ON table USING gin(name gin_trgm_ops);
```

**Naming convention:** `idx_<table>_<column(s)>` — use underscores, lowercase.

### 5. Rules

- Always use `IF NOT EXISTS` — idempotent migrations
- PK and UNIQUE constraints already create indexes — never duplicate them
- Partial indexes are preferred over full indexes when a boolean filter is always present (e.g., `WHERE deleted = false`)
- Column order in composite indexes matters: most selective / most filtered column first
- Do NOT propose indexes for tiny tables (< 1000 rows expected) unless there's a specific query pattern
- Extensions (e.g., `pg_trgm`) must be created in a prior migration: `CREATE EXTENSION IF NOT EXISTS pg_trgm;`
- Run `./mvnw clean package -DskipTests` after creating the migration to verify
