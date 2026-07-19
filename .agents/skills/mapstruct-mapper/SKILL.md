---
name: mapstruct-mapper
description: Create or update MapStruct mappings among request records, entities, MongoDB documents, Redis cache DTOs, events, and response records. Use whenever project data is converted between layers.
---

# MapStruct Mapper

1. Read the target service `AGENTS.md`, existing mapper config, source and target types, and mapper tests.
2. Perform layer conversions only through MapStruct. Do not add entity or DTO conversion helpers such as manual `toResponse()` implementations.
3. Follow the existing `componentModel`, injection strategy, reporting policy, and shared mapper configuration.
4. Use record DTOs. Apply `@Builder` to response and cache DTOs according to project conventions.
5. Ignore generated IDs, audit fields, soft-delete state, credentials, roles, and owned associations unless the use case explicitly maps them.
6. Use `@MappingTarget` for update and patch operations. Preserve immutable and separately managed fields.
7. Prefer explicit mapping for security-sensitive, enriched, nested, or differently named fields.
8. Do not place business logic, repository access, or remote calls in a mapper.
9. Define focused mapper tests. Only `test-writer` may modify `src/test`; other roles hand the scenarios to the root agent. Run them through `scripts/dev.sh`.
