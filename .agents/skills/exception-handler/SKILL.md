---
name: exception-handler
description: Create or update domain exceptions, business error codes, exception response DTOs, and ordered Spring exception handlers. Use for API error mapping, validation failures, or catch-all behavior.
---

# Exception Handler

1. Read the root and service `AGENTS.md` plus the current exception package before adding anything.
2. Reuse an existing exception and business error code when its semantics match.
3. Keep service-specific code ranges and response shapes consistent with current handlers.
4. Put domain mappings in a dedicated `@RestControllerAdvice` with `@Order(1)`.
5. Keep the catch-all handler in a separate advice with `@Order()`.
6. Return response DTOs, never entities. Use record DTOs and `@Builder` where the current response convention requires it.
7. Do not expose stack traces, secrets, internal SQL, or implementation details.
8. Keep logs in English and select levels consistently with existing handlers.
9. Define tests for the exact HTTP status, business code, and response body. Only `test-writer` may modify `src/test`; other roles hand the scenarios to the root agent. Run tests through `scripts/dev.sh` only.
