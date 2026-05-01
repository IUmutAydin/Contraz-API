---
name: spring-boot-crud
description: Create new CRUD endpoints, services, or controllers following project conventions
---

## When to use
When you need to create a new REST endpoint, controller, or service method in this Spring Boot project.

## Prerequisites
Before creating CRUD operations, **always read these files for context**:

1. `docs/debate-core-schema.md` — Table/column definitions, ENUM types, constraints, and relationships. Ensures DTOs match the actual schema.
2. The corresponding entity class in `src/main/java/com/founder/debateapp/entity/<feature>/` — Field names, types, and JPA annotations.
3. If the feature has a MongoDB document counterpart, also check `.opencode/skills/document-design/SKILL.md`.

Never create DTOs or endpoints based solely on assumptions — the schema doc is the source of truth.

## Modular Co-location Rule

**CRITICAL:** Before creating any file, determine whether the new CRUD operation belongs to an **existing domain** or a **new domain**.

### Existing Domain → Extend existing files

If the new entity logically belongs to an existing domain (same subfolder grouping), **do NOT create new files**. Add methods, DTOs, and logic to existing classes within that domain's subfolder.

**Decision criteria — entity belongs to existing domain if:**
- It has a direct FK relationship to the domain's primary entity (e.g., `UserProfile` → `User`)
- It's a 1:1 or owned entity of the domain (e.g., `OutboxEvent` is standalone → new domain)
- The endpoints naturally extend the domain's API path (e.g., `/user/me/profile` → `user` domain)

**Example: UserProfile**

`UserProfile` is 1:1 with `User` → it belongs to the `user` domain:

| Layer | Action |
|-------|--------|
| Controller | Add endpoints to **existing** `controller/user/UserController.java` |
| Service | Add methods to **existing** `service/user/UserService.java` (inject `UserProfileRepository`) |
| Repository | Create `repository/user/UserProfileRepository.java` (new file, same `user/` folder) |
| Mapper | Add mapping methods to **existing** `mapper/UserMapper.java` |
| Request DTOs | Create in **existing** `dto/request/user/` folder |
| Response DTOs | Update **existing** `dto/response/user/UserResponse.java` or create alongside it |

**What NOT to do:** Never create `controller/userprofile/`, `service/userprofile/`, etc.

### New Domain → Create new subfolder

If the entity is independent with no strong ownership tie to an existing domain, create a **new subfolder** across all layers.

**Example: Debate** (independent entity with its own sub-entities)

| Layer | Location |
|-------|----------|
| Controller | `controller/debate/DebateController.java` |
| Service | `service/debate/DebateService.java` |
| Repository | `repository/debate/DebateRepository.java` |
| Mapper | `mapper/DebateMapper.java` |
| Request DTOs | `dto/request/debate/` |
| Response DTOs | `dto/response/debate/` |

Debate sub-entities (DebateParticipant, Vote, DebateOutcome) → also live in `debate/` subfolders since they are owned by the Debate domain.

### Domain Ownership Map

Use this as reference when deciding:

| Domain | Primary Entity | Owned Entities | Subfolder |
|--------|---------------|----------------|-----------|
| user | User | UserProfile, Token | `user/` |
| debate | Debate | DebateParticipant, Vote, DebateOutcome, Tag (via debate_tags) | `debate/` |
| auth | — (flow-based) | — | `auth/` |
| outbox | OutboxEvent | — | `outbox/` |

## Step-by-step

### 1. Create Request DTOs
Location: `src/main/java/com/founder/debateapp/dto/request/<domain>/`

```java
package com.founder.debateapp.dto.request.<domain>;

import jakarta.validation.constraints.*;
import java.time.LocalDate;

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
Location: `src/main/java/com/founder/debateapp/dto/response/<domain>/`

```java
package com.founder.debateapp.dto.response.<domain>;

import java.time.Instant;

public record Response(
    Integer id,
    String name,
    Instant createdAt
) {}
```

- Java `record` type only
- No validation annotations
- Include `id` and `createdAt` from BaseEntity
- Never expose `deleted`, `updatedAt`, or `password`

### 3. Create Controller
Location: `src/main/java/com/founder/debateapp/controller/<domain>/`

```java
@RestController
@RequestMapping("/<domain>")
@RequiredArgsConstructor
@Tag(name = "<Domain>")
public class Controller {

    private final Service service;

    @GetMapping("/me")
    public ResponseEntity<Response> getProfile(@AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(service.get(currentUser.getId()));
    }

    @PostMapping
    public ResponseEntity<Response> create(@RequestBody @Valid CreateRequest request) {
        return ResponseEntity.ok(service.create(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Response> update(@PathVariable Integer id, @RequestBody @Valid UpdateRequest request) {
        return ResponseEntity.ok(service.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Integer id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
```

Rules:
- Always return `ResponseEntity<T>`
- Use `@AuthenticationPrincipal User currentUser` for authenticated endpoints
- Use `/me` pattern when user accesses own data (no ID in path)
- Use `@Valid` on every request body
- Add `@Tag(name = "...")` for Swagger grouping

### 4. Create Service
Location: `src/main/java/com/founder/debateapp/service/<domain>/`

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
    public Response create(CreateRequest request) {
        var entity = mapper.toEntity(request);
        repository.save(entity);
        return mapper.toResponse(entity);
    }

    @Transactional
    public Response update(Integer id, UpdateRequest request) {
        var entity = findById(id);
        mapper.updateFromRequest(request, entity);
        repository.save(entity);
        return mapper.toResponse(entity);
    }

    @Transactional
    public void delete(Integer id) {
        var entity = findById(id);
        entity.setDeleted(true);
        repository.save(entity);
    }

    private Entity findById(Integer id) {
        return repository.findById(id)
                .orElseThrow(() -> new IllegalStateException("Not found"));
    }
}
```

Rules:
- `@Transactional` on ALL write operations
- Use mapper for ALL entity ↔ DTO conversions — never manual mapping
- Soft delete only: `entity.setDeleted(true)` — never `repository.delete()`
- Use `var` for local variables
- Constructor injection via `@RequiredArgsConstructor`

### 5. Existing File Modification Rules

When adding methods to **existing** files (extending a domain):

- **Controller:** Add new `@GetMapping` / `@PostMapping` / etc. methods. Inject additional services if needed.
- **Service:** Add new methods. Inject additional repositories/mappers via existing constructor injection (`@RequiredArgsConstructor` handles this).
- **Mapper:** Add new `@Mapping` methods. Keep `unmappedTargetPolicy = IGNORE` and `nullValuePropertyMappingStrategy = IGNORE`.
- **Response DTO:** If the existing response needs new fields, update the existing record. If it's a completely different shape, create a new record in the same folder.
- **Repository:** Create a new interface file in the same domain folder (e.g., `repository/user/UserProfileRepository.java`).

Do NOT refactor or restructure existing working code. Only add what's needed.
