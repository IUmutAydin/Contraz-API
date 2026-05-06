---
name: kafka-event
description: Kafka inter-service communication — producer (user-service) and consumer (debate-service) patterns
---

## When to use
When you need to add a new Kafka event (user-service producer) or consume an existing event (debate-service consumer), or set up Kafka communication between services.

## Architecture

```
user-service (Producer)                        debate-service (Consumer)
┌──────────────────────┐                        ┌───────────────────────────────┐
│ Publishes events to   │  Kafka topic           │ Consumes events from           │
│ topic: user.events    │──────────────────────→ │ topic: user.events             │
│                        │                        │                                │
│ UserCreatedEvent      │                        │ → MongoDB: UserProfileDocument │
│ UserUpdatedEvent      │                        │ → Redis: CachedUserProfile     │
│ ProfileUpdatedEvent   │                        │                                │
│ UserDeletedEvent      │                        │                                │
└──────────────────────┘                        └───────────────────────────────┘
```

---

## Producer Side (user-service)

### Key: userId.toString()
### Topic: `user.events`
### Serialization: JSON (Jackson)

### UserEventProducer

```java
@Service
@RequiredArgsConstructor
@Slf4j
public class UserEventProducer {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public void publishUserCreated(User user) {
        publish(new UserCreatedEvent(
            user.getId(), user.getEmail(),
            user.getFirstName(), user.getLastName(),
            user.getRoles().stream().map(Role::getName).toList()
        ));
    }

    private void publish(Object event) {
        try {
            String payload = objectMapper.writeValueAsString(event);
            String key = extractUserId(event);
            kafkaTemplate.send("user.events", key, payload);
        } catch (JsonProcessingException e) {
            log.error("Failed to publish event: {}", event, e);
        }
    }
}
```

### Event Record Template

```java
package com.founder.userservice.kafka.event;

public record UserCreatedEvent(
    Integer userId,
    String email,
    String firstName,
    String lastName,
    List<String> roles
) {}
```

### Events Catalog

| Event | Fields | Trigger |
|-------|--------|---------|
| UserCreatedEvent | userId, email, firstName, lastName, roles | AuthenticationService.register() |
| UserUpdatedEvent | userId, email, firstName, lastName, enabled | UserService.updateUser() |
| ProfileUpdatedEvent | userId, bio, education, location, avatarUrl | UserService profile update |
| UserDeletedEvent | userId | UserService.deleteAccount() |

---

## Consumer Side (debate-service)

### UserEventConsumer — NOT YET IMPLEMENTED (CRITICAL TODO)

```java
@Component
@RequiredArgsConstructor
@Slf4j
public class UserEventConsumer {

    private final MongoUserProfileRepository mongoUserProfileRepository;
    private final UserProfileCacheService userProfileCacheService;

    @KafkaListener(topics = "user.events", groupId = "debate-service")
    public void consume(String message) {
        try {
            var event = objectMapper.readValue(message, UserEvent.class);
            // Route by event type
            handleEvent(event);
        } catch (Exception e) {
            log.error("Failed to consume user event", e);
        }
    }

    private void handleEvent(UserEvent event) {
        switch (event.type()) {
            case "UserCreated" -> handleUserCreated(event);
            case "UserUpdated" -> handleUserUpdated(event);
            case "ProfileUpdated" -> handleProfileUpdated(event);
            case "UserDeleted" -> handleUserDeleted(event);
        }
    }
}
```

### Consumer Dependencies (already exist)

| Component | Location | Purpose |
|-----------|----------|---------|
| `MongoUserProfileRepository` | `repository/mongo/` | Upsert UserProfileDocument |
| `UserProfileCacheService` | `service/redis/` | Cache CachedUserProfile in Redis |
| `UserProfileDocument` | `document/user/` | MongoDB document for user projections |
| `CachedUserProfile` | `service/redis/cache/` | Redis hash DTO |

### Consumer Actions

| Event | MongoDB Action | Redis Action |
|-------|---------------|-------------|
| UserCreated | upsert UserProfileDocument | cacheProfile() |
| UserUpdated | update fields | cacheProfile() |
| ProfileUpdated | update bio/education/avatar/location | cacheProfile() |
| UserDeleted | mark deleted / remove | invalidateCache() |

---

## Rules

- **user-service: producer only** — never consumes
- **debate-service: consumer only** — never produces (internal events use Spring ApplicationEvent, not Kafka)
- **Key:** `userId.toString()` — ensures ordering per user
- **Serialization:** JSON (Jackson ObjectMapper)
- **Consumer group:** `debate-service`
- **Error handling:** Log + skip. No DLQ yet.
- **No cross-service FK:** Consumer stores projections only (UserProfileDocument, CachedUserProfile)
