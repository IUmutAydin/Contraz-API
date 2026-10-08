---
name: outbox-sync
description: Transactional Outbox pattern for debate-service internal PG → MongoDB + Redis sync
---

## When to use
When you need to implement data sync between PostgreSQL and MongoDB within debate-service, or add direct MongoDB read/write services.

**Note:** This skill applies to **debate-service only** (`com.founder.debateservice`). user-service does NOT have MongoDB/Redis/outbox.

## Prerequisites
1. Read existing entity classes in `entity/debate/`
2. Read `.opencode/skills/document-design/SKILL.md` for MongoDB document classes
3. Read `.opencode/skills/entity-design/SKILL.md` for entity rules

---

## Architecture Overview

debate-service uses **two data flow patterns** internally:

```
┌──────────────────────────────────────────────────────────────────┐
│  PATTERN 1 — Outbox Sync (PG writes → MongoDB + Redis)          │
│  Debate CRUD, participant changes, votes                        │
│  PostgreSQL is source of truth. MongoDB/Redis get projections.  │
├──────────────────────────────────────────────────────────────────┤
│  PATTERN 2 — Direct MongoDB Write (PG not involved)             │
│  Chat messages, arguments, reactions                             │
│  MongoDB is the primary store. No PG table.                     │
└──────────────────────────────────────────────────────────────────┘
```

**Note:** User data sync (MongoDB UserProfileDocument + Redis CachedUserProfile) is handled via **Kafka consumer** (see `.opencode/skills/kafka-event/SKILL.md`), NOT outbox pattern.

---

## Service Layer Structure

```
service/
├── core/                    # PG-First services (write to PG + outbox)
│   ├── DebateService.java
│   ├── ParticipantService.java
│   └── VoteService.java
│
├── document/                # Mongo-First services (direct read/write)
│   ├── debate/
│   │   ├── ArgumentService.java      # Direct write
│   │   ├── ChatService.java          # Direct write
│   │   ├── ReactionService.java      # Direct write
│   │   └── SessionService.java       # Read/write
│   └── user/
│       └── UserProfileDocumentService.java  # Read (populated by Kafka)
│
├── redis/                   # Cache services
│   ├── DebateCacheService.java
│   ├── UserProfileCacheService.java
│   └── PresenceService.java
│
├── query/                   # Read orchestration
│   └── DebateQueryService.java
│
└── sync/                    # Outbox + listeners
    ├── outbox/
    │   ├── OutboxHelper.java
    │   └── OutboxProcessor.java
    ├── listener/
    │   ├── mongo/
    │   │   ├── MongoDebateSessionListener.java
    │   │   └── MongoParticipantListener.java
    │   └── redis/
    │       ├── RedisDebateCacheListener.java
    │       └── RedisBroadcastListener.java
    └── event/               # Event record classes
```

---

## Pattern 1 — Transactional Outbox Sync

### Flow

```
CoreService (PG)
  ├── 1. Save entity to PG
  ├── 2. OutboxHelper.publishAndSave(event) — same @Transactional
  └── 3. Publish Spring ApplicationEvent

Listener (@TransactionalEventListener AFTER_COMMIT + @Async)
  ├── 4. Upsert MongoDB document
  ├── 5. Update Redis cache
  └── 6. Mark outbox_events row as processed=true

OutboxProcessor (@Scheduled fallback, every 30s)
  └── Finds unprocessed rows → processes them
```

### OutboxHelper Usage

```java
@Service
@RequiredArgsConstructor
public class DebateService {
    private final DebateRepository debateRepository;
    private final OutboxHelper outboxHelper;

    @Transactional
    public DebateResponse create(Integer creatorId, DebateCreateRequest request) {
        var debate = mapper.toEntity(request);
        debate.setCreatorId(creatorId);
        debateRepository.save(debate);

        outboxHelper.publishAndSave(
            AggregateType.DEBATE,
            String.valueOf(debate.getId()),
            EventType.DEBATE_CREATED,
            new DebateCreatedEvent(debate.getId(), creatorId, debate.getTitle(), ...)
        );

        return mapper.toResponse(debate);
    }
}
```

### Listener Template

```java
@Component
@RequiredArgsConstructor
@Slf4j
public class MongoDebateSessionListener {

    private final SessionService sessionService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateCreated(DebateCreatedEvent event) {
        try {
            sessionService.createSession(event);
        } catch (Exception e) {
            log.error("Failed to sync DebateCreatedEvent for debateId={}", event.debateId(), e);
        }
    }
}
```

Rules:
- **ALWAYS** `@TransactionalEventListener(phase = AFTER_COMMIT)`
- **ALWAYS** `@Async`
- Wrap in try-catch — failure must not crash the app
- Outbox row stays unprocessed on failure → OutboxProcessor retries

---

## Pattern 2 — Direct MongoDB Write

**When:** Feature data does NOT need PostgreSQL.

Examples: Chat messages, Arguments, Reactions — high-frequency, append-only.

### Template

```java
@Service
@RequiredArgsConstructor
public class ChatService {

    private final MongoTemplate mongoTemplate;

    public void addMessage(Integer debateId, MessageItem message) {
        // Aggregation pipeline or direct update via MongoTemplate
    }
}
```

Rules:
- Lives in `service/document/<domain>/`
- Uses `MongoTemplate` only — NO `MongoRepository` extend
- No `@Transactional`
- No outbox — this data never goes to PostgreSQL

---

## Enum Classes

### AggregateType (debate-service only — NO USER/PROFILE)

```java
public enum AggregateType {
    DEBATE,
    PARTICIPANT,
    VOTE,
    RESULT,
    ARGUMENT,
    REACTION,
    CHAT
}
```

### EventType

```java
public enum EventType {
    DEBATE_CREATED,
    DEBATE_UPDATED,
    DEBATE_STARTED,
    DEBATE_COMPLETED,
    DEBATE_CANCELLED,
    PARTICIPANT_JOINED,
    PARTICIPANT_INVITED,
    PARTICIPANT_ACCEPTED,
    PARTICIPANT_LEFT,
    PARTICIPANT_KICKED,
    PARTICIPANT_REJOINED,
    VOTE_CAST,
    RESULT_DECIDED,
    ARGUMENT_ADDED,
    ARGUMENT_UPDATED,
    REACTION_ADDED,
    CHAT_MESSAGE_SENT,
    CHAT_MESSAGE_EDITED,
    CHAT_MESSAGE_DELETED
}
```

**Note:** USER_CREATED, USER_UPDATED, USER_DELETED are NOT in this enum — they come from user-service via Kafka, not from outbox.

---

## General Rules

- **Outbox row and entity write MUST be in the same `@Transactional`**
- **`@TransactionalEventListener(AFTER_COMMIT)`** for all DB-sync events
- **`@Async`** on all listeners — never block the request thread
- **Try-catch in every listener** — MongoDB/Redis failure must not crash the app
- **Outbox is a safety net** — listeners handle events in real-time; processor is fallback only
- **Direct Mongo services never touch outbox**
- **Never mix core and document logic in one service**
- **Event records are immutable** — use `record`
