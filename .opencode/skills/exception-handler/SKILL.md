---
name: exception-handler
description: Create or update domain exceptions, business error codes, exception response DTOs, and ordered Spring exception handlers. Use for API error mapping, validation failures, or catch-all behavior.
---

# Exception Handler

## Code ranges (reserved bands, one enum per service)

| Service | Catalog class | Domain band | Generic band |
|---------|---------------|-------------|--------------|
| user-service | `user-service/.../exception/handler/BusinessErrorCodes.java` | 300–363 (auth/token 300s, social 320s, club 330s, email 340s, moderation 350s, oauth deletion 355s, legal 360s) | 390–396 |
| debate-service | `debate-service/.../exception/handler/BusinessErrorCodes.java` | 400–471 (debate/participant 400s, club 420s, content 430s, vote 440s, voice 450–452, moderation 470–471) | 490–496 |
| file-service | `file-service/.../exception/handler/BusinessErrorCodes.java` | 500–510 (file 500–504, club access 510) | 590–596 |
| notification-service | `notification-service/.../exception/handler/BusinessErrorCodes.java` | 600 (`NOTIFICATION_NOT_FOUND` — new codes follow) | 690–696 |
| api-gateway | `api-gateway/.../error/GatewayErrorCodes.java` | 700 `AUTHENTICATION_REQUIRED`, 701 `INVALID_TOKEN`, 710 `RATE_LIMIT_EXCEEDED` | — |

Each entry is `(int code, HttpStatus, English message)`. The enum is the **single source
of truth**; the human readable mirror is `docs/api-docs/01-error-codes.md` (keep that
file in sync via its owning docs agent).

## Real layout — identical in all four services

Package `<service>.exception.handler`, files:

| File | Role |
|------|------|
| `DomainExceptionHandler.java` | `@RestControllerAdvice @Order(1)` — concrete `@ExceptionHandler(<Domain)Exception>` methods for `exception/error/<domain>/*Exception` records |
| `GlobalExceptionHandler.java` | catch-all advice `@Order()` — validation failures (`@Valid`, `MethodArgumentNotValidException` → `VALIDATION_ERROR`), parameter rejects, conflicts, generic 500s |
| `ExceptionResponse.java` | canonical response record (code, message, optional detail) |
| `ErrorResponseFactory.java` | builds the canonical body |
| `ErrorResponseWriter.java` | security-bridge writer used by `SecurityConfig` entry point and access denied handler (`AUTHENTICATION_REQUIRED`/`ACCESS_DENIED`) |
| `BusinessErrorCodes.java` | the code enum |

The domain exception class hierarchy: `exception/error/<domain>/` contains a
`<Domain>Exception` per aggregate (e.g. debate `DebateException`, `ParticipantException`,
`VoteException`, `ReactionException`, file `FileException`, user `AuthenticationException`,
`EmailException`) — each carries a `BusinessErrorCodes`. Do **not** invent per-service
handler class names: the real pair is `DomainExceptionHandler` + `GlobalExceptionHandler`
in every service (root rule 7: `@Order(1)` domain, catch-all `@Order()`).

## Error domain packages

| Service | Packages under `exception/error/` |
|---------|-----------------------------------|
| user-service | `authentication, club, email, legal, moderation, oauth, social, user` |
| debate-service | `argument, chat, club, debate, moderation, participant, reaction, tag, voice, vote` |
| file-service | `club/{ClubAccessDeniedException}`, `file/{FileAccessDeniedException, FileNotFoundException, FileStateInvalidException, FileTooLargeException, UnsupportedFileTypeException}` |
| notification-service | `notification/` |
| api-gateway | `error/` (ExceptionResponse, ErrorResponseFactory, ErrorResponseWriter, GatewayErrorCodes — reactive WebFilter layer, no servlet advice) |

## Generic band semantics

| Suffix block | Code | Meaning |
|--------------|------|---------|
| 90 | `VALIDATION_ERROR` | bean validation failures |
| 91 | `RESOURCE_CONFLICT` | state/concurrency conflicts |
| 92 | `SERVER_ERROR` | fatal 500 |
| 93 | `INVALID_PARAMETER` | single parameter reject |
| 94 | `INVALID_REQUEST` | whole-request reject |
| 95 | `AUTHENTICATION_REQUIRED` | security entry point (no auth) |
| 96 | `ACCESS_DENIED` | security denial |

Keep HTTP statuses aligned with the enum (`NOT_FOUND`, `FORBIDDEN`, `CONFLICT`,
`BAD_REQUEST`, `SERVICE_UNAVAILABLE`, `TOO_MANY_REQUESTS`, `PRECONDITION_REQUIRED`,
`UNAUTHORIZED`,`BAD_GATEWAY`, `CONTENT_TOO_LARGE`, `UNSUPPORTED_MEDIA_TYPE`).

## Adding a new error — checklist

1. Domain exception + business error code in the correct service band (reserve the next
   free decade block — debate voice used 450–452 exactly that way).
2. Map it in `DomainExceptionHandler` with an `@ExceptionHandler` method returning the
   canonical `ExceptionResponse`; the catch-all never sees domain errors.
3. Errors thrown inside consumer code must surface as DLT retries (see `kafka-event`
   skill), not as HTTP — keep handler usage REST-side.
4. Update `docs/api-docs/01-error-codes.md` through the docs owner so tables match the enum.
5. Test handler mapping in `src/test/...` (unit `BusinessErrorCodesTest` +
   handler unit tests; controller ITs assert exact codes like 436/452) — see
   `test-pattern` skill.

## Gateway

`api-gateway/.../error/GatewayErrorCodes.java` is a separate reactive layer:
`JwtAuthenticationFilter` writes 700/701 and `RateLimiterFilter` writes 710 +
`Retry-After` header through `ErrorResponseWriter`. Gateway codes must never appear in
downstream enums and vice versa.

## Anchor index (exact paths)

| Item | Path |
|------|------|
| debate handler set | `debate-service/src/main/java/com/founder/debateservice/exception/handler/` — `BusinessErrorCodes.java`, `DomainExceptionHandler.java`, `GlobalExceptionHandler.java`, `ExceptionResponse.java`, `ErrorResponseFactory.java`, `ErrorResponseWriter.java` |
| user handler set | `user-service/src/main/java/com/founder/userservice/exception/handler/` — same six files |
| file handler set | `file-service/src/main/java/com/founder/fileservice/exception/handler/` — same six files |
| notification handler set | `notification-service/src/main/java/com/founder/notificationservice/exception/handler/` — same six files |
| Gateway error set | `api-gateway/src/main/java/com/founder/gateway/error/` — `GatewayErrorCodes.java`, `ExceptionResponse.java`, `ErrorResponseFactory.java`, `ErrorResponseWriter.java` (no HTTP advice) |
| Domain error packages | `user-service/.../exception/error/` (`authentication`, `club`, `email`, `legal`, `moderation`, `oauth`, `social`, `user`), `debate-service/.../exception/error/` (`argument`, `chat`, `club`, `debate`, `moderation`, `participant`, `reaction`, `tag`, `voice`, `vote`), `file-service/.../exception/error/` (`club`, `file`), `notification-service/.../exception/error/notification/` |
| Security wiring | `<service>/src/main/java/com/founder/<pkg>/security/SecurityConfig.java` (`AuthenticationEntryPoint` / `AccessDeniedHandler` → `ErrorResponseWriter`) |
| Catalog mirror | `docs/api-docs/01-error-codes.md` |

Featured enum excerpts (transcribed):

```java
// user-service BusinessErrorCodes (300 band)
BAD_CREDENTIALS(300, UNAUTHORIZED, "Login and / or Password is incorrect"),
VERIFICATION_TOKEN_INVALID(301, BAD_REQUEST, "Verification token is invalid"),
ACCOUNT_ALREADY_ACTIVATED(302, BAD_REQUEST, "Account is already activated"),
// debate-service BusinessErrorCodes (450 band)
VOICE_PROVIDER_UNAVAILABLE(450, SERVICE_UNAVAILABLE, "Voice provider is unavailable"),
VOICE_ACTION_FORBIDDEN(451, FORBIDDEN, "You are not allowed to perform this voice action"),
VOICE_SPEAKER_CAPACITY_REACHED(452, CONFLICT, "Voice stage has reached maximum speaker capacity"),
// notification-service
NOTIFICATION_NOT_FOUND(600, NOT_FOUND, "Notification not found"),
// api-gateway
AUTHENTICATION_REQUIRED(700, UNAUTHORIZED, "Authentication is required"),
INVALID_TOKEN(701, UNAUTHORIZED, "Access token is invalid or expired"),
RATE_LIMIT_EXCEEDED(710, TOO_MANY_REQUESTS, "Too many requests"),
```

## Common failure modes (reject in review)

- Duplicating a second catch-all advice without explicit `@Order` values — the domain
  handler must be `@Order(1)` and the catch-all `@Order()` or the map order breaks
  (root rule 7).
- Inventing per-service named handlers in any service — the pair
  `DomainExceptionHandler` + `GlobalExceptionHandler` is the only layout.
- Reusing a downstream code in the gateway (or the reverse) — bands are disjoint:
  300s user, 400s debate, 500s file, 600s notification, 700s gateway.
- Writing non-English messages or comments in handler code.
- Mapping an exception to a `HttpStatus` that contradicts the band semantics —
  code/HTTP pairs live in the enum and contract tests assert them.
- Editing `docs/api-docs/01-error-codes.md` separately from the enum — the enum changes
  first, the doc mirrors it through its owning docs agent.
- Mapping Kafka consumer failures into HTTP-style handlers — consumer errors ride the
  retry/DLT flow (see `kafka-event`), not REST advice.
- Swallowing security authorizations into domain handlers — security path entry points
  delegate to `ErrorResponseWriter` and only the two security codes.
