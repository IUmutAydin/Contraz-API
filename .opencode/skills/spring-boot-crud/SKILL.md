---
name: spring-boot-crud
description: Create new CRUD endpoints, services, or controllers following project conventions
---

## When to use
When you need to create a new REST endpoint, controller, or service method in this Spring Boot project.

## Step-by-step

### 1. Create Request DTOs
Location: `src/main/java/com/founder/debateapp/dto/request/<feature>/`

```java
package com.founder.debateapp.dto.request.<feature>;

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
Location: `src/main/java/com/founder/debateapp/dto/response/<feature>/`

```java
package com.founder.debateapp.dto.response.<feature>;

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
Location: `src/main/java/com/founder/debateapp/controller/<feature>/`

```java
@RestController
@RequestMapping("/<feature>")
@RequiredArgsConstructor
@Tag(name = "<Feature>")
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
Location: `src/main/java/com/founder/debateapp/service/<feature>/`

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

