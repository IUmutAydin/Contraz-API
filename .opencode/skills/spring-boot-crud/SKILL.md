---
name: spring-boot-crud
description: Create new CRUD endpoints, services, or controllers following project conventions
---

## When to use
When you need to create a new REST endpoint, controller, or service method in any microservice.

## Prerequisites
Before creating CRUD operations, **always read the existing code** in the target service:
1. The corresponding entity class in `entity/<feature>/`
2. Existing controllers/services in the same domain for patterns
3. If the feature has a MongoDB document counterpart, also check `.opencode/skills/document-design/SKILL.md`

Never create DTOs or endpoints based solely on assumptions.

## Service-Specific Conventions

### user-service (com.founder.userservice)
- Controllers: `controller/` (AuthenticationController, UserController)
- Auth: `@AuthenticationPrincipal UserPrincipal currentUser` → `currentUser.id()`
- Public endpoints: `/auth/**` (no auth required)
- Protected endpoints: `/user/me/**` (HeaderAuth required)
- Kafka: Publish events via `UserEventProducer`

### debate-service (com.founder.debateservice)
- Controllers: `controller/debate/`, `controller/presence/`
- Auth: `@AuthenticationPrincipal UserPrincipal currentUser` → `currentUser.id()`
- PG-First services: `service/core/` (writes to PG + outbox)
- Mongo-First services: `service/document/` (writes to MongoDB directly)
- Redis services: `service/redis/` (cache only)
- Query orchestration: `service/query/DebateQueryService`
- No User entity — all user references are `Integer userId`

## Modular Co-location Rule

### Existing Domain → Extend existing files

If the new entity logically belongs to an existing domain, **do NOT create new files**. Add methods to existing classes.

### New Domain → Create new subfolder

If the entity is independent, create a **new subfolder** across all layers.

### Domain Ownership Map

#### user-service
| Domain | Primary Entity | Owned Entities |
|--------|---------------|----------------|
| user | User | UserProfile, Token |
| role | Role | — |

#### debate-service
| Domain | Primary Entity | Owned Entities |
|--------|---------------|----------------|
| debate | Debate | DebateParticipant, Vote, DebateOutcome, Tag |
| outbox | OutboxEvent | — |

## Step-by-step

### 1. Create Request DTOs
Location: `src/main/java/com/founder/<service>/dto/request/`

```java
package com.founder.<service>.dto.request;

import jakarta.validation.constraints.*;

public record CreateRequest(
    @NotBlank @Size(min = 2, max = 50)
    String name
) {}
```

- Java `record` type only
- Jakarta Validation annotations on every field
- PUT request: all fields required
- PATCH request: all fields nullable (no `@NotBlank`/`@NotNull`)

### 2. Create Response DTO
Location: `src/main/java/com/founder/<service>/dto/response/`

```java
package com.founder.<service>.dto.response;

import java.time.Instant;

public record Response(
    Integer id,
    String name,
    Instant createdAt
) {}
```

- Java `record` with `@Builder` (via MapStruct)
- Include `id` and `createdAt`
- Never expose `deleted`, `updatedAt`, or `password`

### 3. Create Controller

```java
@RestController
@RequestMapping("/<domain>")
@RequiredArgsConstructor
@Tag(name = "<Domain>")
public class Controller {

    private final Service service;

    @GetMapping
    public ResponseEntity<Response> get(@AuthenticationPrincipal UserPrincipal currentUser) {
        return ResponseEntity.ok(service.get(currentUser.id()));
    }

    @PostMapping
    public ResponseEntity<Response> create(@AuthenticationPrincipal UserPrincipal currentUser,
                                            @RequestBody @Valid CreateRequest request) {
        return ResponseEntity.ok(service.create(currentUser.id(), request));
    }
}
```

Rules:
- Always return `ResponseEntity<T>`
- Use `@AuthenticationPrincipal UserPrincipal currentUser` → `currentUser.id()`
- Use `@Valid` on every request body
- Add `@Tag(name = "...")` for Swagger grouping

### 4. Create Service

```java
@Service
@RequiredArgsConstructor
public class Service {

    private final Repository repository;
    private final Mapper mapper;

    public Response get(Integer id) {
        return mapper.toResponse(findById(id));
    }

    @Transactional
    public Response create(Integer userId, CreateRequest request) {
        var entity = mapper.toEntity(request);
        repository.save(entity);
        return mapper.toResponse(entity);
    }

    private Entity findById(Integer id) {
        return repository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Not found"));
    }
}
```

Rules:
- `@Transactional` on ALL write operations
- Use mapper for ALL entity ↔ DTO conversions — never manual mapping
- Soft delete only: `entity.setDeleted(true)` — never `repository.delete()`
- Constructor injection via `@RequiredArgsConstructor`

### 5. Existing File Modification Rules

When adding methods to **existing** files:
- Do NOT refactor or restructure existing working code. Only add what's needed.
- Inject additional services/repositories via constructor injection.
