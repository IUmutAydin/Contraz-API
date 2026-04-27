---
name: mongodb-indexing
description: Propose and apply MongoDB indexes via mongosh or Spring Data auto-indexing
---

## When to use

When a new MongoDB collection has been designed (or an existing one needs optimization) and indexing decisions need to be made. This skill guides the agent to **propose** indexes, get user approval, and apply them.

## Workflow

### 1. Analyze the collection

Read the collection's document structure (from `docs/debate-core-schema.md` or code). Identify:

- **Fields used in equality queries** — first in compound index
- **Fields used in range/sort queries** — second in compound index
- **Embedded fields queried** — dot notation indexes
- **Fields that must be unique** — unique indexes
- **TTL requirements** — TTL indexes for expiring documents
- **Text search fields** — text indexes

### 2. Propose indexes to the user

Present a numbered list with reason for each.

Example:

```
Koleksiyon: debate_sessions

Önerilen indexler:

Eşleştirme:
  1. { debateId: 1, roundNumber: 1 } UNIQUE — bir debate'in round'una hızlı erişim
  2. { debateId: 1 } — debate bazlı session listesi

Embedded alan:
  3. { "arguments.userId": 1 } — kullanıcının argument'lerini bulma
  4. { "participantEvents.userId": 1 } — kullanıcının katılım geçmişi

Hangilerini ekleyelim? (numara veya "hepsi" veya "hiçbiri")
```

### 3. Wait for user decision

Do NOT create any index without user approval. The user may:
- Accept all
- Accept specific ones by number
- Reject all
- Suggest different ones

### 4. Apply indexes

MongoDB indexes are NOT applied via Flyway. Two approaches:

#### Approach A: Spring Data @Indexed / @CompoundIndex (recommended for managed entities)

```java
@Document(collection = "debate_sessions")
@CompoundIndex(name = "idx_debate_round", def = "{'debateId': 1, 'roundNumber': 1}", unique = true)
@CompoundIndex(name = "idx_debate_id", def = "{'debateId': 1}")
public class DebateSession {
    // ...
}
```

Enable auto-indexing in `application-dev.yml`:
```yaml
spring:
  data:
    mongodb:
      auto-index-creation: true
```

> **Warning:** Auto-index-creation should be `false` in production. Use Approach B for prod.

#### Approach B: mongosh / MongoDB Atlas UI (for production)

Connect to MongoDB and run:

```javascript
// Connect
mongosh "mongodb://admin:1234@localhost:27017/debate_app_mongo?authSource=admin"

// Create index
db.debate_sessions.createIndex(
    { debateId: 1, roundNumber: 1 },
    { unique: true, name: "idx_debate_round" }
);

// Create index on embedded field
db.debate_sessions.createIndex(
    { "arguments.userId": 1 },
    { name: "idx_arguments_userId" }
);

// View indexes
db.debate_sessions.getIndexes();

// Drop index
db.debate_sessions.dropIndex("idx_debate_round");
```

### Syntax Reference

```javascript
// Single field
db.collection.createIndex({ field: 1 });                    // 1 = ascending
db.collection.createIndex({ field: -1 });                   // -1 = descending

// Compound
db.collection.createIndex({ field1: 1, field2: -1 });

// Unique
db.collection.createIndex({ field: 1 }, { unique: true });

// Named
db.collection.createIndex({ field: 1 }, { name: "idx_custom_name" });

// Partial (partialFilterExpression)
db.collection.createIndex(
    { status: 1 },
    { partialFilterExpression: { deleted: false } }
);

// TTL (auto-expire documents after N seconds)
db.collection.createIndex({ createdAt: 1 }, { expireAfterSeconds: 86400 });

// Text index (one per collection)
db.collection.createIndex({ content: "text", title: "text" });

// Background (non-blocking in production)
db.collection.createIndex({ field: 1 }, { background: true });
```

### 5. Rules

- `_id` is already indexed — never propose an index on `_id`
- MongoDB creates only ONE index per `createIndex` call — compound indexes handle multiple fields
- ESR Rule: **E**quality first, **S**ort second, **R**ange last in compound indexes
- Unique indexes on embedded arrays are per-element (be careful with array fields)
- TTL indexes only work on Date fields — not on Instant/string timestamps
- Text indexes are heavy — use only when full-text search is actually needed
- For documents with arrays (like `arguments`, `messages`), indexing embedded fields (`"arguments.userId"`) creates a multikey index automatically
- Do NOT propose indexes for small collections (< 1000 documents expected) unless there's a specific query pattern
