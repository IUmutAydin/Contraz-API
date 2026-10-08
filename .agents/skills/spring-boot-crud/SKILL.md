---
name: spring-boot-crud
description: Implement or modify Spring Boot CRUD behavior across the Contraz-API services. Use for controllers, request and response DTOs, services, repositories, validation, transactions, and soft-delete workflows.
---

# Spring Boot CRUD

1. Read the root and target service `AGENTS.md`, then inspect the full existing request path from controller through persistence and tests.
2. Determine the domain owner and data-flow pattern before designing the change: PG-first, Mongo-first, Redis-first, or read orchestration.
3. Extend existing domain files when the capability belongs to an existing aggregate. Create a new package slice only for a genuinely new domain.
4. Use record request and response DTOs, Jakarta validation, Lombok, constructor injection, and MapStruct.
5. Keep controllers thin. They must call services, never repositories, and never expose entities.
6. Read authenticated users through `@AuthenticationPrincipal UserPrincipal`. Downstream services validate gateway headers; they do not parse JWTs.
7. Use `org.springframework.transaction.annotation.Transactional` for PostgreSQL writes and preserve the outbox row in the same transaction.
8. Soft-delete entities according to the current domain. Do not introduce hard deletion without an explicit requirement.
9. Do not add synchronous inter-service REST calls or cross-service foreign keys. Use enriched Kafka events.
10. Do not add dependencies without user approval.
11. Define unit and integration tests proportionally to risk. Only `test-writer` may modify `src/test`; other roles hand the scenarios to the root agent. Run compile and tests only through `scripts/dev.sh`.
