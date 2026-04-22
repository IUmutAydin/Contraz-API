---
name: mapstruct-mapper
description: Create or modify MapStruct mappers for DTO ↔ Entity conversion
---

## When to use
When you need to create a new mapper interface or add mapping methods to an existing one.

## Mapper Configuration (always use these)
```java
@Mapper(componentModel = "spring",
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE,
        unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface FeatureMapper {
}
```

- `componentModel = "spring"` — Spring bean, injected via constructor
- `nullValuePropertyMappingStrategy = IGNORE` — null fields skipped (PATCH support)
- `unmappedTargetPolicy = ReportingPolicy.IGNORE` — BaseEntity fields auto-ignored

## Required Methods Per Entity

### 1. Create: `toEntity(Request)`
```java
@Mapping(target = "id", ignore = true)          // DB-generated
@Mapping(target = "password", ignore = true)     // Encoded in service
@Mapping(target = "roles", ignore = true)        // Set in service
@Mapping(target = "accountLocked", ignore = true)
@Mapping(target = "enabled", ignore = true)
@Mapping(target = "tokens", ignore = true)
Entity toEntity(CreateRequest request);
```

### 2. Response: `toResponse(Entity)`
```java
Response toResponse(Entity entity);
```
No special mapping needed — field names must match or use `@Mapping`.

### 3. Update (PUT): `updateFromRequest(Request, @MappingTarget Entity)`
```java
@Mapping(target = "password", ignore = true)
@Mapping(target = "roles", ignore = true)
@Mapping(target = "accountLocked", ignore = true)
@Mapping(target = "enabled", ignore = true)
@Mapping(target = "tokens", ignore = true)
void updateFromRequest(UpdateRequest request, @MappingTarget Entity entity);
```

### 4. Patch (PATCH): `patchFromRequest(Request, @MappingTarget Entity)`
```java
@Mapping(target = "password", ignore = true)
@Mapping(target = "roles", ignore = true)
@Mapping(target = "accountLocked", ignore = true)
@Mapping(target = "enabled", ignore = true)
@Mapping(target = "tokens", ignore = true)
@Mapping(target = "email", ignore = true)        // Email has separate flow
void patchFromRequest(PatchRequest request, @MappingTarget Entity entity);
```

## Critical Rules

1. **Password NEVER passes through mapper** — always encoded in service layer
2. **Email changes ignored in mapper** — `@Mapping(target = "email", ignore = true)` in patch
3. **Security-sensitive fields always ignored**: `password`, `roles`, `accountLocked`, `enabled`, `tokens`
4. **BaseEntity fields** (`createdAt`, `updatedAt`, `deleted`) — do NOT add `@Mapping(ignore)` for these; `unmappedTargetPolicy = IGNORE` handles them
5. **Never return entity from controller** — always convert to response DTO first

## After Changes

MapStruct generates implementation classes at compile time. Check `target/generated-sources/annotations/` for generated code if debugging mapping issues.
