---
name: outbox-sync
description: Transactional Outbox pattern, event-driven architecture, and hybrid service layer conventions for PostgreSQL ↔ MongoDB sync
---

## When to use
When you need to implement data sync between PostgreSQL and MongoDB, create event-driven workflows (notifications, invitations), or add direct MongoDB read/write services for features that bypass PostgreSQL entirely.

## Prerequisites
1. `docs/debate-core-schema.md` — Outbox table structure (Section 3), outbox event types reference, MongoDB document structures (Section 2)
2. `.opencode/skills/entity-design/SKILL.md` — OutboxEvent entity definition
3. `.opencode/skills/document-design/SKILL.md` — MongoDB document classes
4. `.opencode/skills/spring-boot-crud/SKILL.md` — Modular co-location rules for service layer

---

## Architecture Overview

This project uses **three data flow patterns**. The skill covers all three.

```
┌──────────────────────────────────────────────────────────────────┐
│  PATTERN 1 — Outbox Sync (PG writes → MongoDB projection)       │
│  User registration, debate CRUD, participant status changes      │
│  PostgreSQL is source of truth. MongoDB gets a read projection.  │
├──────────────────────────────────────────────────────────────────┤
│  PATTERN 2 — Direct MongoDB Write (PG not involved)             │
│  Chat messages, badges, leaderboard, session activity log        │
│  MongoDB is the primary store for these features. No PG table.   │
├──────────────────────────────────────────────────────────────────┤
│  PATTERN 3 — Event-Driven Notifications (cross-cutting)          │
│  Email on invitation, push on debate start, badge award triggers │
│  Does NOT write to DB — delegates to email/push/other services.  │
└──────────────────────────────────────────────────────────────────┘
```

---

## Service Layer Structure

```
service/
├── core/                    # PostgreSQL-backed services (write/read)
│   ├── auth/
│   │   └── AuthenticationService.java
│   ├── email/
│   │   ├── EmailService.java
│   │   └── EmailTemplateName.java
│   └── user/
│       └── UserService.java
│
├── document/                # MongoDB-backed services (direct read/write)
│   ├── user/
│   │   └── UserProfileDocumentService.java
│   ├── debate/
│   │   ├── DebateSessionDocumentService.java
│   │   ├── DebateChatDocumentService.java        # Direct write
│   │   └── DebateActionDocumentService.java      # Direct write
│   ├── badge/
│   │   └── BadgeDocumentService.java             # Direct write
│   └── leaderboard/
│       └── LeaderboardDocumentService.java       # Direct write
│
└── sync/                    # Event listeners + outbox processing
    ├── listener/            # @TransactionalEventListener / @EventListener
    │   ├── OutboxSyncListener.java               # PG→Mongo sync on outbox events
    │   ├── DebateEventListener.java              # Debate lifecycle notifications
    │   └── ParticipantEventListener.java         # Invitation/acceptance notifications
    ├── outbox/
    │   └── OutboxProcessor.java                  # @Scheduled fallback recovery
    └── event/               # Event DTO classes (Spring ApplicationEvent payloads)
        ├── UserCreatedEvent.java
        ├── UserUpdatedEvent.java
        ├── DebateCreatedEvent.java
        ├── DebateStartedEvent.java
        ├── ParticipantInvitedEvent.java
        ├── VoteCastEvent.java
        └── ...
```

### Naming Rules

| Layer | Location | Suffix | Example |
|-------|----------|--------|---------|
| PG Service | `service/core/<domain>/` | none | `UserService`, `DebateService` |
| Mongo Service | `service/document/<domain>/` | `DocumentService` suffix | `DebateChatDocumentService`, `BadgeDocumentService` |
| Event Listener | `service/sync/listener/` | `Listener` suffix | `OutboxSyncListener`, `DebateEventListener` |
| Outbox Processor | `service/sync/outbox/` | `Processor` suffix | `OutboxProcessor` |
| Event DTO | `service/sync/event/` | `Event` suffix | `UserCreatedEvent`, `ParticipantInvitedEvent` |

---

## Event DTO Classes

Location: `service/sync/event/`

Every event is a Java **record** that carries the minimal data needed by listeners. Events are published via Spring's `ApplicationEventPublisher`.

### Template

```java
package com.founder.debateapp.sync.event;

public record UserCreatedEvent(
    Integer userId,
    String firstName,
    String lastName,
    String userName,
    String email
) {}
```

### Event Catalog

Events are split into two categories:

**Sync Events** (trigger outbox → MongoDB projection):
- `UserCreatedEvent` — after user registration + activation
- `UserUpdatedEvent` — after profile update/patch
- `UserDeletedEvent` — after soft-delete
- `ProfileCreatedEvent` — after UserProfile entity created
- `ProfileUpdatedEvent` — after UserProfile updated
- `DebateCreatedEvent` — after debate creation
- `DebateUpdatedEvent` — after debate update
- `DebateStartedEvent` — when debate goes LIVE
- `DebateCompletedEvent` — when debate ends
- `DebateCancelledEvent` — when debate is cancelled
- `ParticipantInvitedEvent` — after invitation
- `ParticipantAcceptedEvent` — after acceptance
- `ParticipantLeftEvent` — after leaving
- `VoteCastEvent` — after vote

**Notification Events** (trigger emails, push, in-app):
- `DebateInvitationEvent` — email to invited user
- `DebateStartingSoonEvent` — reminder before scheduled debate
- `DebateResultEvent` — notification to participants
- `BadgeAwardedEvent` — notification to user

### Event Design Rules

- Use `record` — immutable, minimal payload
- Include `aggregateId` (entity PK) — never the full entity
- Include only fields listeners actually need — no lazy-loaded proxies
- One event per business action — never reuse events for different actions
- Do NOT extend `ApplicationEvent` — use POJO records, Spring supports them since 4.2+

---

## Pattern 1 — Transactional Outbox Sync

**When:** Data lives in PostgreSQL as source of truth. MongoDB needs a read-optimized projection.

### Flow

```
Controller
  └── CoreService (PG)
        ├── 1. Save entity to PG table
        ├── 2. Save outbox_events row to PG (same @Transactional)
        └── 3. Publish Spring ApplicationEvent

OutboxSyncListener (@TransactionalEventListener AFTER_COMMIT)
  └── DocumentService (Mongo)
        ├── 4. Upsert MongoDB document
        └── 5. Mark outbox_events row as processed=true

OutboxProcessor (@Scheduled fallback)
  └── Finds unprocessed rows → processes them → marks as processed
```

### Step 1: Core Service (Publisher)

```java
package com.founder.debateapp.service.core.user;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final OutboxEventRepository outboxRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final UserMapper userMapper;

    @Transactional
    public UserResponse updateProfile(Integer userId, UserUpdateRequest request) {
        var user = findById(userId);
        userMapper.updateFromRequest(request, user);
        userRepository.save(user);

        var payload = new UserUpdatedEvent(
            user.getId(), user.getFirstName(), user.getLastName(),
            user.getUserName(), user.getEmail()
        );
        saveOutbox(AggregateType.USER, String.valueOf(user.getId()), EventType.USER_UPDATED, payload);
        eventPublisher.publishEvent(payload);

        return userMapper.toResponse(user);
    }

    private void saveOutbox(AggregateType aggregateType, String aggregateId,
                            EventType eventType, Object payload) {
        outboxRepository.save(OutboxEvent.builder()
                .aggregateType(aggregateType)
                .aggregateId(aggregateId)
                .eventType(eventType)
                .payload(payload)
                .processed(false)
                .build());
    }
}
```

Rules:
- `saveOutbox()` MUST be in the same `@Transactional` as entity save — if outbox save fails, entity save rolls back too
- Publish event AFTER both saves succeed — `eventPublisher.publishEvent()` after `saveOutbox()`
- Payload: pass the event record directly — serialized to JSONB via Hibernate 6 `@JdbcTypeCode(SqlTypes.JSON)`

### Step 2: Event Listener

```java
package com.founder.debateapp.sync.listener;

@Service
@RequiredArgsConstructor
public class OutboxSyncListener {

    private final UserProfileDocumentService userProfileDocumentService;
    private final OutboxEventRepository outboxRepository;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleUserCreated(UserCreatedEvent event) {
        try {
            userProfileDocumentService.createFromEvent(event);
            markProcessed(String.valueOf(event.userId()), AggregateType.USER);
        } catch (Exception e) {
            log.error("Failed to sync UserCreatedEvent for userId={}", event.userId(), e);
            // Outbox row stays unprocessed → scheduled processor will retry
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleUserUpdated(UserUpdatedEvent event) {
        try {
            userProfileDocumentService.updateFromEvent(event);
            markProcessed(String.valueOf(event.userId()), AggregateType.USER);
        } catch (Exception e) {
            log.error("Failed to sync UserUpdatedEvent for userId={}", event.userId(), e);
        }
    }

    private void markProcessed(String aggregateId, AggregateType aggregateType) {
        outboxRepository.findTopByAggregateTypeAndAggregateIdAndProcessedFalse(
                aggregateType, aggregateId
        ).ifPresent(outbox -> {
            outbox.setProcessed(true);
            outbox.setProcessedAt(Instant.now());
            outboxRepository.save(outbox);
        });
    }
}
```

Rules:
- **ALWAYS** use `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)` — never `@EventListener` for DB-sync events. This guarantees PG transaction is committed before MongoDB write.
- **ALWAYS** use `@Async` — MongoDB write should not block the HTTP response
- Wrap in try-catch — if MongoDB write fails, outbox row stays `processed=false` → fallback processor retries
- Mark outbox row as `processed=true` only AFTER successful MongoDB write

### Step 3: Fallback Outbox Processor

```java
package com.founder.debateapp.sync.outbox;

@Service
@RequiredArgsConstructor
@Slf4j
public class OutboxProcessor {

    private final OutboxEventRepository outboxRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Scheduled(fixedDelay = 30000, initialDelay = 60000)
    public void processPendingEvents() {
        var pending = outboxRepository
                .findAllByProcessedFalseOrderByCreatedAtAsc(PageRequest.of(0, 100));

        for (var event : pending) {
            try {
                var appEvent = deserializeEvent(event);
                eventPublisher.publishEvent(appEvent);
                event.setProcessed(true);
                event.setProcessedAt(Instant.now());
                outboxRepository.save(event);
            } catch (Exception e) {
                log.error("Outbox recovery failed for eventId={}, type={}",
                        event.getId(), event.getEventType(), e);
            }
        }
    }

    private Object deserializeEvent(OutboxEvent event) {
        return switch (event.getEventType()) {
            case USER_CREATED -> jsonToRecord(event.getPayload(), UserCreatedEvent.class);
            case USER_UPDATED -> jsonToRecord(event.getPayload(), UserUpdatedEvent.class);
            case DEBATE_CREATED -> jsonToRecord(event.getPayload(), DebateCreatedEvent.class);
            // ... all event types
        };
    }
}
```

Rules:
- `@Scheduled(fixedDelay = 30000)` — runs every 30 seconds
- Batch processing with `PageRequest.of(0, 100)` — never load all unprocessed rows at once
- Re-publishes as Spring event → listeners handle it the same way
- If processing fails, row stays unprocessed → will be retried next cycle
- Do NOT add `@EnableScheduling` yet — add when implementing

---

## Pattern 2 — Direct MongoDB Write

**When:** Feature data does NOT need PostgreSQL. MongoDB is the primary store.

Examples:
- **Chat messages** (`debate_chat`) — high-frequency, append-only, no relational integrity needed
- **Badges** — user achievement tracking, read-heavy
- **Leaderboard** — aggregated scores, frequently updated
- **Session activity** — real-time event logging during live debates

### Flow

```
Controller
  └── DocumentService (Mongo)
        └── Directly read/write MongoDB — no PG, no outbox
```

### Template

```java
package com.founder.debateapp.service.document.debate;

@Service
@RequiredArgsConstructor
public class DebateChatDocumentService {

    private final DebateChatRepository chatRepository;

    public DebateChatDocument findByDebateId(Integer debateId) {
        return chatRepository.findBySessionDebateId(debateId);
    }

    public void addMessage(Integer debateId, MessageItem message) {
        var doc = findByDebateId(debateId);
        if (doc == null) {
            doc = DebateChatDocument.builder()
                    .session(SessionEmbed.builder().debateId(debateId).build())
                    .messages(new ArrayList<>())
                    .build();
        }
        doc.getMessages().add(message);
        doc.setUpdatedAt(Instant.now());
        chatRepository.save(doc);
    }

    public void editMessage(Integer debateId, String messageId, String newContent) {
        var doc = findByDebateId(debateId);
        doc.getMessages().stream()
                .filter(m -> m.getMessageId().equals(messageId))
                .findFirst()
                .ifPresent(m -> {
                    m.setContent(newContent);
                    m.setEditedAt(Instant.now());
                });
        chatRepository.save(doc);
    }
}
```

Rules:
- Lives in `service/document/<domain>/` — NOT in `service/core/`
- Uses Spring Data MongoDB repository (e.g., `DebateChatRepository extends MongoRepository`)
- No `@Transactional` — MongoDB transactions only needed for multi-document operations
- No outbox — this data never goes to PostgreSQL
- Controller calls document service directly for these features

---

## Pattern 3 — Event-Driven Notifications

**When:** Business action triggers side-effects (email, push notification, in-app alert) that are NOT database sync.

### Flow

```
CoreService (PG)
  └── Publish NotificationEvent

NotificationListener (@EventListener or @TransactionalEventListener)
  └── Delegate to EmailService, PushService, etc.
```

### Example: Debate Invitation Email

```java
// Event
public record DebateInvitationEvent(
    Integer debateId,
    String topic,
    Integer inviterUserId,
    String inviterName,
    String inviteeEmail
) {}

// Listener
@Component
@RequiredArgsConstructor
@Slf4j
public class ParticipantEventListener {

    private final EmailService emailService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleInvitation(DebateInvitationEvent event) {
        try {
            emailService.sendDebateInvitation(
                event.inviteeEmail(), event.inviterName(), event.topic()
            );
        } catch (MessagingException e) {
            log.error("Failed to send invitation email for debateId={}", event.debateId(), e);
        }
    }
}
```

Rules:
- Use `@TransactionalEventListener(AFTER_COMMIT)` when event is published inside a `@Transactional` method
- Use `@EventListener` when event is published outside a transaction
- Always `@Async` — notifications must not block the request thread
- Always wrap in try-catch — notification failure must NOT break the main flow
- Notification failures are logged but NOT retried via outbox — outbox is for data sync only

---

## Controller Layer — Hybrid Read/Write Split

Controllers can call both core (PG) and document (Mongo) services:

```java
@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
@Tag(name = "User")
public class UserController {

    private final UserService userService;                       // PG writes
    private final UserProfileDocumentService profileDocService;  // Mongo reads

    @GetMapping("/me")
    public ResponseEntity<UserResponse> getProfile(@AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(profileDocService.getProfile(currentUser.getId()));
    }

    @PutMapping("/me")
    public ResponseEntity<UserResponse> updateProfile(
            @AuthenticationPrincipal User currentUser,
            @RequestBody @Valid UserUpdateRequest request
    ) {
        return ResponseEntity.ok(userService.updateProfile(currentUser.getId(), request));
    }
}
```

- **Read (GET):** MongoDB document service — fast, denormalized, read-optimized
- **Write (POST/PUT/PATCH/DELETE):** PostgreSQL core service — triggers outbox sync to MongoDB
- **Direct Mongo features (chat, badges):** Document service for both read AND write

---

## OutboxEvent Entity — JSONB Payload with Hibernate 6

```java
package com.founder.debateapp.entity.outbox;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "outbox_events")
public class OutboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "event_id")
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "aggregate_type", nullable = false)
    private AggregateType aggregateType;

    @Column(name = "aggregate_id", nullable = false, length = 50)
    private String aggregateId;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false)
    private EventType eventType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "payload", nullable = false, columnDefinition = "jsonb")
    private Object payload;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "processed", nullable = false)
    private boolean processed = false;

    @Column(name = "processed_at")
    private Instant processedAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
    }
}
```

- `aggregateType` → PostgreSQL `aggregate_type` ENUM (not VARCHAR)
- `eventType` → PostgreSQL `event_type` ENUM (not VARCHAR)
- `@JdbcTypeCode(SqlTypes.JSON)` — Hibernate 6 native JSON mapping, no extra converter needed
- `payload` stored as JSONB — PostgreSQL can query/index it natively
- Java type: `Object` — Hibernate serializes the event record to JSON automatically
- No `BaseEntity` — outbox has its own timestamp fields (`createdAt`, no `updatedAt`, no `deleted`)

### Enum Classes

Location: `entity/outbox/` (same package as OutboxEvent)

```java
package com.founder.debateapp.entity.outbox;

public enum AggregateType {
    USER,
    PROFILE,
    DEBATE,
    PARTICIPANT,
    VOTE,
    RESULT,
    ARGUMENT,
    REACTION,
    CHAT
}
```

```java
package com.founder.debateapp.entity.outbox;

public enum EventType {
    USER_CREATED,
    USER_UPDATED,
    USER_DELETED,

    PROFILE_CREATED,
    PROFILE_UPDATED,

    DEBATE_CREATED,
    DEBATE_UPDATED,
    DEBATE_STARTED,
    DEBATE_COMPLETED,
    DEBATE_CANCELLED,

    PARTICIPANT_INVITED,
    PARTICIPANT_ACCEPTED,
    PARTICIPANT_LEFT,
    PARTICIPANT_JOINED,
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

Both enums map 1:1 to the PostgreSQL ENUM types defined in `docs/debate-core-schema.md`.

---

## OutboxEvent Repository

```java
package com.founder.debateapp.repository.outbox;

import com.founder.debateapp.entity.outbox.*;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    List<OutboxEvent> findAllByProcessedFalseOrderByCreatedAtAsc(Pageable pageable);

    Optional<OutboxEvent> findTopByAggregateTypeAndAggregateIdAndProcessedFalse(
            AggregateType aggregateType, String aggregateId
    );
}
```

---

## Full Event Catalog with Routing

All `AggregateType` and `EventType` values map to PostgreSQL ENUM types defined in `docs/debate-core-schema.md`.

| Event DTO | EventType (enum) | AggregateType (enum) | Publisher (Core Service) | Listener | Target |
|-----------|--------------------------|----------|--------|
| `UserCreatedEvent` | USER_CREATED | USER | AuthenticationService.activate() | OutboxSyncListener | user_profiles (Mongo) |
| `UserUpdatedEvent` | USER_UPDATED | USER | UserService.updateProfile/patchProfile() | OutboxSyncListener | user_profiles (Mongo) |
| `UserDeletedEvent` | USER_DELETED | USER | UserService.delete() | OutboxSyncListener | user_profiles (Mongo) |
| `ProfileCreatedEvent` | PROFILE_CREATED | PROFILE | UserService (after UserProfile created) | OutboxSyncListener | user_profiles (Mongo) |
| `ProfileUpdatedEvent` | PROFILE_UPDATED | PROFILE | UserService (after UserProfile updated) | OutboxSyncListener | user_profiles (Mongo) |
| `DebateCreatedEvent` | DEBATE_CREATED | DEBATE | DebateService.create() | OutboxSyncListener | debate_sessions (Mongo) |
| `DebateUpdatedEvent` | DEBATE_UPDATED | DEBATE | DebateService.update() | OutboxSyncListener | debate_sessions (Mongo) |
| `DebateStartedEvent` | DEBATE_STARTED | DEBATE | DebateService.start() | OutboxSyncListener + DebateEventListener | debate_sessions (Mongo) + notifications |
| `DebateCompletedEvent` | DEBATE_COMPLETED | DEBATE | DebateService.complete() | OutboxSyncListener + DebateEventListener | debate_sessions (Mongo) + result notifications |
| `DebateCancelledEvent` | DEBATE_CANCELLED | DEBATE | DebateService.cancel() | OutboxSyncListener | debate_sessions (Mongo) |
| `ParticipantInvitedEvent` | PARTICIPANT_INVITED | PARTICIPANT | DebateService.inviteParticipant() | OutboxSyncListener + ParticipantEventListener | debate_participants (Mongo) + invitation email |
| `ParticipantAcceptedEvent` | PARTICIPANT_ACCEPTED | PARTICIPANT | DebateService.acceptInvitation() | OutboxSyncListener | debate_participants (Mongo) |
| `ParticipantLeftEvent` | PARTICIPANT_LEFT | PARTICIPANT | DebateService.leaveDebate() | OutboxSyncListener | debate_participants (Mongo) |
| `VoteCastEvent` | VOTE_CAST | VOTE | VoteService.castVote() | OutboxSyncListener | debate_sessions (Mongo) |
| `DebateInvitationEvent` | — (notification only) | — | DebateService.inviteParticipant() | ParticipantEventListener | Email only |
| `DebateStartingSoonEvent` | — (notification only) | — | @Scheduled (check scheduled debates) | DebateEventListener | Push notification |
| `DebateResultEvent` | — (notification only) | — | DebateService.complete() | DebateEventListener | In-app notification |
| `BadgeAwardedEvent` | — (notification only) | — | BadgeDocumentService (direct Mongo) | BadgeEventListener | In-app notification |

---

## Migration Checklist

When moving current services to the new structure:

| Current | New Location | Action |
|---------|-------------|--------|
| `service/auth/AuthenticationService.java` | `service/core/auth/AuthenticationService.java` | Move |
| `service/email/EmailService.java` | `service/core/email/EmailService.java` | Move |
| `service/email/EmailTemplateName.java` | `service/core/email/EmailTemplateName.java` | Move |
| `service/user/UserService.java` | `service/core/user/UserService.java` | Move |

All `repository/`, `controller/`, `dto/`, `mapper/`, `entity/` package paths remain unchanged — only `service/` gets the `core/` / `document/` / `sync/` split.

---

## General Rules

- **Outbox row and entity write MUST be in the same `@Transactional`** — atomicity guarantees no orphan events
- **`@TransactionalEventListener(AFTER_COMMIT)`** for all DB-sync events — guarantees PG commit before Mongo write
- **`@Async`** on all listeners — never block the request thread for sync/notifications
- **Try-catch in every listener** — MongoDB/notification failure must not crash the app
- **Outbox is a safety net, not the primary path** — listeners handle events in real-time; processor is fallback only
- **Direct Mongo services never touch outbox** — they write to MongoDB directly, no PG involved
- **Never mix core and document logic in one service** — if a method needs both PG and Mongo, use two separate services and coordinate via events
- **Event records are immutable** — use `record`, never modify after creation
- **Payload in outbox must be serializable to JSON** — records are naturally serializable
