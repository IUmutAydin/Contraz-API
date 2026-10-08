---
name: document-design
description: Create new MongoDB Document classes or modify existing ones following project conventions
---

## When to use
When you need to create a new MongoDB `@Document` class or modify fields/embedded structures on an existing document.

## Prerequisites
Before creating or modifying a document, **always read the schema design first**:

1. `docs/debate-core-schema.md` — Section 2 (MongoDB Document Structures) contains all collection definitions, field types, embedded objects, and example JSON documents.
2. If the document has a PostgreSQL entity counterpart, also check `.opencode/skills/entity-design/SKILL.md` for the entity class.

Never create a document based solely on assumptions — the schema doc is the source of truth.

## Rules

### Top-Level Document Requirements
- Annotate with `@Document(collection = "collection_name")`
- ID type: `String` (MongoDB ObjectId) with `@Id`
- Use `@CreatedDate` / `@LastModifiedDate` for timestamps (same as JPA BaseEntity pattern)
- No `deleted` field — soft delete is a PostgreSQL concept; MongoDB documents are synced projections

### Lombok Annotations (always all 6)
```java
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "collection_name")
```

### Timestamps
- Use `Instant` — same convention as JPA entities
- `@CreatedDate` on `createdAt` (updatable = false equivalent)
- `@LastModifiedDate` on `updatedAt`
- Requires `@EnableMongoAuditing` on the application class (or a config class)

### Field Naming
- Java: `camelCase` — Spring Data MongoDB auto-converts to `camelCase` in stored documents
- No need for `@Field` unless the stored name differs from Java field name
- Exception: explicitly use `@Field` for clarity on critical fields like `debateId`, `userId`

### Embedded Documents
- **No** `@Document` annotation — plain Java classes
- **No** `@Id` field — embedded documents don't have their own ID
- Same Lombok annotations: `@Getter`, `@Setter`, `@Builder`, `@NoArgsConstructor`, `@AllArgsConstructor`
- Named descriptively: `SessionEmbed`, `UserEmbed`, `ArgumentItem`, `MessageItem`, etc.
- Placed in the same package as the parent document class

### Embedding Strategy (from schema doc)
- `session` object: `{ debateId, topic, format, status }` — embedded in participants, actions, chat
- `user` object: `{ userId, firstName, lastName, userName }` — embedded wherever userId appears
- `creator` object: `{ userId, firstName, lastName, userName }` — embedded in debate_sessions

### Collections vs Arrays
- Use `List<T>` for array fields (arguments, messages, events, participants, reactions)
- Initialize with `@Builder.Default` to avoid null: `@Builder.Default private List<T> items = new ArrayList<>()`

### Package Structure
```
src/main/java/com/founder/debateapp/document/
├── debate/
│   ├── DebateSessionDocument.java          # debate_sessions collection
│   ├── DebateParticipantDocument.java      # debate_participants collection
│   ├── DebateActionDocument.java           # debate_actions collection
│   ├── DebateChatDocument.java             # debate_chat collection
│   ├── embed/
│   │   ├── SessionEmbed.java               # { debateId, topic, format, status }
│   │   ├── UserEmbed.java                  # { userId, firstName, lastName, userName }
│   │   ├── ArgumentItem.java               # single argument in debate_actions
│   │   ├── ReactionItem.java               # single reaction in debate_actions
│   │   ├── MessageItem.java                # single message in debate_chat
│   │   ├── ParticipantItem.java            # single participant in debate_participants
│   │   └── EventItem.java                  # single event in debate_participants
├── user/
│   └── UserProfileDocument.java            # user_profiles collection
```

### Templates

#### Top-Level Document
```java
package com.founder.debateservice.document.<feature>;

import lombok.*;
import org.springframework.data.annotation.*;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "collection_name")
public class FeatureDocument {

    @Id
    private String id;

    @CreatedDate
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;
}
```

#### Embedded Document (User)
```java
package com.founder.debateservice.document.<feature>.embed;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserEmbed {

    private Integer userId;
    private String firstName;
    private String lastName;
    private String userName;
}
```

#### Embedded Document (Session)
```java
package com.founder.debateservice.document.debate.embed;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SessionEmbed {

    private Integer debateId;
    private String topic;
    private String format;
    private String status;
}
```

#### Document with Embedded Session + Array Items
```java
package com.founder.debateservice.document.debate;

import com.founder.debateservice.document.debate.embed.*;
import lombok.*;
import org.springframework.data.annotation.*;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "debate_actions")
public class DebateActionDocument {

    @Id
    private String id;

    private SessionEmbed session;

    @Builder.Default
    private List<ArgumentItem> arguments = new ArrayList<>();

    @Builder.Default
    private List<ReactionItem> reactions = new ArrayList<>();

    @CreatedDate
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;
}
```

### Indexing

> Ref: https://docs.spring.io/spring-data/mongodb/reference/mongodb/mapping/mapping-index-management.html

MongoDB indexes are defined **as annotations on the Document class** — no mongosh, no separate scripts.
Auto-index creation is **OFF by default** since Spring Data MongoDB 3.0. Enable it via config.

#### Enable Auto-Index Creation

**Development** — `application-dev.yml`:
```yaml
spring:
  data:
    mongodb:
      auto-index-creation: true
```

**Production** — programmatic via `ContextRefreshedEvent` listener (recommended by Spring):
```java
@Component
@RequiredArgsConstructor
public class MongoIndexInitializer {

    private final MongoTemplate mongoTemplate;

    @EventListener(ContextRefreshedEvent.class)
    public void initIndicesAfterStartup() {
        MappingContext<? extends MongoPersistentEntity<?>, MongoPersistentProperty> mappingContext =
                mongoTemplate.getConverter().getMappingContext();
        IndexResolver resolver = new MongoPersistentEntityIndexResolver(mappingContext);

        mappingContext.getPersistentEntities().stream()
                .filter(it -> it.isAnnotationPresent(Document.class))
                .forEach(it -> {
                    IndexOperations indexOps = mongoTemplate.indexOps(it.getType());
                    resolver.resolveIndexFor(it.getType()).forEach(indexOps::ensureIndex);
                });
    }
}
```

#### Annotation Types

**`@Indexed`** — Single field index (on the field):

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `unique` | boolean | false | Unique constraint |
| `direction` | Direction | ASC | ASC or DESC |
| `expireAfterSeconds` | int | -1 | TTL index (only on Date/Instant fields) |
| `partialFilter` | String | "" | Partial filter expression |
| `sparse` | boolean | false | Only index docs with the field |
| `name` | String | "" | Custom index name |
| `background` | boolean | true | Create in background |

```java
@Indexed(unique = true)
private Integer debateId;

@Indexed(direction = Direction.DESC)
private Instant createdAt;

@Indexed(expireAfterSeconds = 86400)
private Instant createdAt; // TTL: auto-delete after 24h
```

**`@CompoundIndex` / `@CompoundIndexes`** — Multi-field index (on the class):

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `name` | String | "" | Index name |
| `def` | String | "" | Field definitions: `"{'field1': 1, 'field2': -1}"` |
| `unique` | boolean | false | Unique constraint |
| `sparse` | boolean | false | Sparse index |
| `partialFilter` | String | "" | Partial filter expression |
| `background` | boolean | true | Create in background |

```java
@Document(collection = "debate_sessions")
@CompoundIndexes({
    @CompoundIndex(name = "idx_status_createdAt", def = "{'status': 1, 'createdAt': -1}"),
    @CompoundIndex(name = "idx_creator_userId", def = "{'creator.userId': 1}"),
    @CompoundIndex(name = "idx_tags", def = "{'tags': 1}")
})
public class DebateSessionDocument { ... }
```

**`@TextIndexed`** — Full-text search (one text index per collection):

```java
@Document(collection = "debate_sessions")
public class DebateSessionDocument {

    @TextIndexed(weight = 2.0f)
    private String topic;

    @TextIndexed
    private String description;
}
```

**`@HashIndexed`** — Hashed index for sharding:

```java
@HashIndexed
private String value;
```

**`@WildcardIndexed`** — Wildcard index on all/pattern fields:

```java
@WildcardIndexed(wildcardProjection = "{ 'metadata.private': 0 }")
private Map<String, Object> metadata;
```

#### Embedded Field Indexes

Use **dot notation** in `@CompoundIndex` for fields inside embedded objects or arrays:

```java
@CompoundIndex(name = "idx_session_debateId", def = "{'session.debateId': 1}")
// session.debateId → embedded SessionEmbed field

@CompoundIndex(name = "idx_arguments_userId", def = "{'arguments.userId': 1}")
// arguments.userId → inside List<ArgumentItem>, creates multikey index automatically
```

#### Index Design Rules

**ESR Rule (Equality → Sort → Range):**

Compound index field order must follow:
1. **E** — exact match filters (`{ status: "LIVE" }`)
2. **S** — sort clauses (`sort({ createdAt: -1 })`)
3. **R** — range comparisons (`{ createdAt: { $gt: ... } }`)

**Left Prefix Rule:**

A compound index `{ a: 1, b: 1, c: 1 }` serves queries on:
- `{ a }` — yes (left prefix)
- `{ a, b }` — yes (left prefix)
- `{ a, b, c }` — yes (full match)
- `{ b }` — **no** (missing left prefix)
- `{ c }` — **no** (missing left prefix)
- `{ b, c }` — **no** (missing left prefix)

Never expect a compound index to serve queries that skip the leftmost field. Add a separate index instead.

**Multikey Indexes (automatic):**

Indexing an array field creates a **multikey index** — one index entry per array element, automatically. No special action needed. Warning: you cannot create a compound multikey index where both fields are in the same array element.

#### When to Add Indexes

- Add indexes **during document creation** if the query pattern is obvious (e.g., `debateId` unique, `status` + `createdAt` for listing)
- For uncertain query patterns, propose indexes to the user before adding
- `_id` is already indexed — never index `_id`
- Do NOT index small collections (< 1000 documents expected) unless there's a specific query pattern
- Text indexes are heavy — use only when full-text search is actually needed
- TTL indexes only work on `Date` / `Instant` fields
- Always name compound indexes explicitly: `name = "idx_<field1>_<field2>"`
- Naming convention: `idx_<field_or_fields>` — lowercase, underscores

### Important Notes
- MongoDB documents are **projections**, not the source of truth — PostgreSQL entities own the data
- Documents are synced via the transactional outbox pattern (outbox_events table → scheduled poller → MongoDB)
- Do NOT add repository or service layers for documents yet — only the document class definitions
- Do NOT add Spring Data MongoDB repository interfaces until the sync mechanism is implemented
