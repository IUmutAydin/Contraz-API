---
name: flyway-migration
description: Create Flyway SQL migration files based on Entity classes with optional indexing and data seeding
---

## When to use
When you need to create a new Flyway migration file — table creation, indexing, data insert/update — based on existing Entity classes.

## Prerequisites
- `flyway-core` dependency must exist in `pom.xml`
- Migration directory: `src/main/resources/db/migration/`
- Database: PostgreSQL 17
- `ddl-auto` should be set to `validate` (not `update`) when using Flyway in production

## Naming Convention

```
V<version>__<description>.sql
```

| Type | Pattern | Example |
|------|---------|---------|
| Table creation | `V1__create_users_table.sql` | First migration |
| Sequential | `V2__create_roles_table.sql` | Next migration |
| Multi-table | `V3__create_tokens_and_user_role_tables.sql` | Related tables together |
| Index | `V4__add_indexes.sql` | Index-only migration |
| Data seed | `V5__seed_roles.sql` | INSERT statements |

**Rules:**
- Version is sequential integer: `1, 2, 3, ...`
- Double underscore `__` separates version from description
- snake_case for description
- One migration per logical change — but related tables can share a file

## Entity → Table Mapping

### Column Type Mapping (Java → PostgreSQL)

| Java Type | PostgreSQL Type | Nullable |
|-----------|----------------|----------|
| `Integer` | `INTEGER` | Depends on field |
| `String` | `VARCHAR(255)` | Depends on field |
| `boolean` | `BOOLEAN` | `NOT NULL DEFAULT false` |
| `LocalDate` | `DATE` | Nullable |
| `LocalDateTime` | `TIMESTAMP` | Nullable |
| `Instant` | `TIMESTAMP WITH TIME ZONE` | Depends on field |

### JPA Annotation → SQL Mapping

| JPA Annotation | SQL Effect |
|----------------|------------|
| `@Column(unique = true)` | Add `UNIQUE` constraint |
| `@Column(nullable = false)` | Add `NOT NULL` |
| `@Column(name = "custom_name")` | Use custom column name |
| `@JoinColumn(name = "fk_col")` | Foreign key column name |
| `@JoinTable` | Separate join table |

## Step-by-Step

### 1. Analyze the Entity class

Read the target entity file AND its parent class (if any) to determine all columns. Agent MUST:

1. **Read the entity class** — extract `@Table(name)`, `@Column` annotations, field types, relationships
2. **Read the parent class** — if entity `extends` another class (e.g., `BaseEntity`), read that class too and include its fields
3. **Build column list** — combine entity's own fields + parent class fields
4. **Skip non-column fields** — `@OneToMany`, `@ManyToMany(mappedBy=...)` fields do NOT become columns (they represent relationships, not table columns)

**Important:** Do NOT hardcode entity references in this skill. Always read the actual Java source files to determine the schema.

### 2. Write the migration SQL

Location: `src/main/resources/db/migration/V<next_version>__<description>.sql`

### Table Creation Template

```sql
CREATE TABLE IF NOT EXISTS table_name (
    -- Primary key
    id_column_name  INTEGER  GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    -- Entity-specific columns (Java field → snake_case)
    column_name     VARCHAR(255),
    email_column    VARCHAR(255)  UNIQUE,
    required_field  VARCHAR(255)  NOT NULL,
    boolean_field   BOOLEAN       NOT NULL DEFAULT false,

    -- Foreign keys
    foreign_key_id  INTEGER       NOT NULL,
    CONSTRAINT fk_table_name_foreign_key
        FOREIGN KEY (foreign_key_id)
        REFERENCES other_table(other_id)
        ON DELETE CASCADE,

    -- Parent class columns (if entity extends BaseEntity or similar)
    created_at      TIMESTAMP WITH TIME ZONE  NOT NULL,
    updated_at      TIMESTAMP WITH TIME ZONE,
    deleted         BOOLEAN                   NOT NULL DEFAULT false
);
```

**Rules:**
- Always use `CREATE TABLE IF NOT EXISTS`
- Primary key: `GENERATED ALWAYS AS IDENTITY` (not `SERIAL`)
- FK constraints: named `fk_<table>_<column>`
- Column order: PK → entity's own fields → FK constraints → parent class fields
- snake_case for all SQL identifiers
- Only include parent class columns if entity actually extends that class — check the `extends` clause

### 3. Ask about indexing

Indexing decisions are handled by the **postgresql-indexing** skill. After writing the table creation SQL, inform the user:

```
Tablo oluşturuldu. Index önerileri için postgresql-indexing skill'ini kullanabilirsin.
```

Do NOT add indexes to the table creation migration. Indexes should be proposed and applied via a separate migration after user approval.

### 4. Data Seeding (optional — only when explicitly requested)

```sql
INSERT INTO table_name (column1, column2, created_at, deleted) VALUES
    ('value1', 'value2', NOW(), false)
ON CONFLICT (column1) DO NOTHING;

UPDATE table_name SET column1 = 'value' WHERE condition;
```

**Rules:**
- Always use `ON CONFLICT ... DO NOTHING` (or `DO UPDATE`) for idempotency
- Provide parent class fields (e.g., `created_at`, `deleted`) if entity extends `BaseEntity`
- Use `NOW()` for timestamps, not hardcoded values

