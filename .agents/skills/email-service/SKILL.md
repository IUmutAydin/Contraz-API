---
name: email-service
description: Implement or modify user-service verification, notification, token, and Thymeleaf email flows. Use for mail templates, activation or reset tokens, confirmation endpoints, and email delivery behavior.
---

# Email Service

## Scope
**user-service only** (`com.founder.userservice`). Paths and classes (all verified):
relative to `user-service/src/main/`.

## Token model (source of truth: real code)

- Tokens are **plain 6-digit numeric codes**: `SecureRandom` digits `[0,10)` appended six
  times, uniqueness retried up to 10 attempts, stored as a plain `String` —
  `user-service/src/main/java/com/founder/userservice/service/authentication/AuthenticationService.java`
  (`generateUniqueCode`). **No hashing, no encoding, no URL-safe/JWT tokens.**
- Expiry is **10 minutes** (`expiresAt = LocalDateTime.now().plusMinutes(10)`),
  `createdAt = LocalDateTime.now()`.
- **Single-use**: the consuming flow sets `status = USED` (+ `validatedAt`) on the
  matched row; a resend revokes stale PENDING rows of the same user/type first
  (issue helpers `generateAndSendToken`, forgotPassword, change flows).
- Key method contract (`AuthenticationService`):

```java
private Token validateToken(String code, TokenType expectedType, String email) {
    var token = tokenRepository.findByTokenAndTypeAndStatus(code, expectedType, TokenStatus.PENDING)
            .orElseThrow(() -> new AuthenticationException(VERIFICATION_TOKEN_INVALID));
    if (!token.getUser().getEmail().equals(email))
        throw new AuthenticationException(VERIFICATION_TOKEN_INVALID);
    if (token.getExpiresAt().isBefore(LocalDateTime.now())) {
        token.setStatus(TokenStatus.EXPIRED);
        tokenRepository.save(token);
        throw new AuthenticationException(VERIFICATION_TOKEN_INVALID);
    }
    return token;
}
```

- Entity `entity/authentication/Token.java`: `Integer id IDENTITY`, `token String`,
  `type`, `status` (both PG native enums via `@JdbcTypeCode(SqlTypes.NAMED_ENUM)`),
  `createdAt`, `expiresAt`, `validatedAt`, `@ManyToOne(fetch = LAZY) User`.
- `entity/authentication/TokenType.java`: `ACTIVATION`, `PASSWORD_RESET`, `EMAIL_CHANGE`.
- `entity/authentication/TokenStatus.java`: `PENDING`, `USED`, `EXPIRED`, `REVOKED`.

## Template → model mapping

| EmailService method | Template (resources/templates/) | Subject | TokenType | Issuer / confirm endpoints |
|---------------------|----------------------------------|---------|-----------|----------------------------|
| `sendActivationEmail` | `activate_account.html` | "Account Activation" | `ACTIVATION` | issue: `POST /auth/register`, `POST /auth/resend-activation`; confirm: `GET /auth/activate-account?token=` |
| `sendPasswordResetEmail` | `password_reset.html` | "Password Reset" | `PASSWORD_RESET` | issue: `POST /auth/forgot-password`; confirm: `POST /auth/reset-password` |
| `sendEmailChangeEmail` | `email_change.html` | "Email Change Confirmation" | `EMAIL_CHANGE` | issue: `POST /user/me/change-email` (code sent to the **new** address); confirm: `POST /user/me/confirm-email` — `service/user/UserService.java` |
| `sendPasswordChangeEmail` | `password_change.html` | "Password Change Confirmation" | `PASSWORD_RESET` (reused) | issue: `POST /user/me/change-password`; confirm: `POST /user/me/confirm-password` — `service/user/UserService.java` |

- All four templates are table-based inline-styled email HTML and render exactly one
  context variable: `th:text="${token}"` in a large code box ("this code expires in 10
  minutes" copy). Keep new templates in the same shape; keep the 10-minute copy in sync
  with `plusMinutes(10)`.
- `service/email/EmailService.java` defines one public method per template — no generic
  dispatcher; adding a template means adding one method + subject.

## Delivery chain

- `config/ResendConfig.java` publishes the `RestClient` bean (`resendRestClient`).
- `EmailService.sendEmail`: renders HTML with `TemplateEngine.process(template, context)`,
  posts to Resend `POST /emails` with
  `dto/request/authentication/ResendEmailRequest.java` (from, to list, subject, html);
  from default `app.mail.from=noreply@mail.contraz.app`.
- Any `RestClientException` → `EMAIL_SEND_FAILED(340)`. The token row stays PENDING —
  delivery failure does not invalidate the code, the user can trigger a resend
  (or `POST /auth/resend-activation`).

## Controllers & auth context

- `controller/authentication/AuthenticationController.java` — `/auth/**` is public
  (gateway skips JWT there): `register`, `check-username`, `authenticate`, `refresh`,
  `logout`, `activate-account`, `resend-activation`, `forgot-password`, `reset-password`.
- `controller/user/UserController.java` — authenticated header endpoints:
  `change-email | confirm-email | change-password | confirm-password` under `/user/me`.
- Hygiene schedulers: `service/authentication/TokenCleanupScheduler.java`,
  `RefreshTokenCleanupScheduler.java`.

## Error band (300s — exception/handler/BusinessErrorCodes.java)

| Code | Enum |
|------|------|
| 300 | `BAD_CREDENTIALS` |
| 301 | `VERIFICATION_TOKEN_INVALID` |
| 302 | `ACCOUNT_ALREADY_ACTIVATED` |
| 340 | `EMAIL_SEND_FAILED` |
| 341 | `OUTBOX_PAYLOAD_SERIALIZATION_FAILED` |

Reuse these before adding new codes; `docs/api-docs/01-error-codes.md` mirrors the enum.

## Rules

1. Never invent token transport: clients submit the 6-digit code via JSON body or token
   query param — no links, no JWT, no base64, no hash compare.
2. Never log codes (English logs only, no code comments).
3. New confirm flow = pair of service methods (issuer + confirmer) + status transitions
   + unit tests; `src/test/java/.../config/TestResendConfig.java` mocks the RestClient
   bean for integration tests (see `test-pattern` skill).
4. The password-change flow reusing `PASSWORD_RESET` type must stay distinguishable from
   forgot-password in tests (different requester identity + endpoints).

## Anchor index (exact paths)

| Item | Path |
|------|------|
| Token service | `user-service/src/main/java/com/founder/userservice/service/authentication/AuthenticationService.java` |
| Token entity/enums | `user-service/src/main/java/com/founder/userservice/entity/authentication/` — `Token.java`, `TokenStatus.java`, `TokenType.java` |
| Email sending | `user-service/src/main/java/com/founder/userservice/service/email/EmailService.java` |
| RestClient config | `user-service/src/main/java/com/founder/userservice/config/ResendConfig.java` |
| Request record | `user-service/src/main/java/com/founder/userservice/dto/request/authentication/ResendEmailRequest.java` |
| Templates | `user-service/src/main/resources/templates/` — `activate_account.html`, `email_change.html`, `password_change.html`, `password_reset.html` |
| Issuer controller | `user-service/src/main/java/com/founder/userservice/controller/authentication/AuthenticationController.java` |
| Change controllers | `user-service/src/main/java/com/founder/userservice/controller/user/UserController.java` |
| Change service | `user-service/src/main/java/com/founder/userservice/service/user/UserService.java` |
| Error band | `user-service/src/main/java/com/founder/userservice/exception/handler/BusinessErrorCodes.java` (300s) |
| Cleanup | `user-service/src/main/java/com/founder/userservice/service/authentication/TokenCleanupScheduler.java`, `RefreshTokenCleanupScheduler.java` |
| Test mock | `user-service/src/test/java/com/founder/userservice/config/TestResendConfig.java` |
| Human catalog | `docs/api-docs/01-error-codes.md` (user-service section) |

Related flows outside this skill: outbox publishing of profile/club changes belongs to
`outbox-sync`; the controller conventions of `AuthenticationController` are held by the
`spring-boot-crud` skill.

## Common failure modes (reject in review)

- Hashing, encoding, or JWT-wrapping the 6-digit code — the model is a plain `String`
  code validated by direct lookup (`findByTokenAndTypeAndStatus`).
- Logging the code or embedding it in any English log/message.
- Issuing a second token without revoking the PENDING ones of the same user/type
  (both residents of `AuthenticationService` do revoke-then-issue).
- Renaming the template context variable away from `token` — all four templates render
  `th:text="${token}"`, and the code path builds only that one variable.
- Treating `EMAIL_SEND_FAILED(340)` as retry/rollback work inside the code — token stays
  PENDING; resending is a user-triggered state transition.
- Letting expiry drift between template copy (10 minutes) and `plusMinutes(10)`.
- Confirm flows that skip the status transition (EXPIRED marking on stale checks, USED +
  `validatedAt` on success).
- Duplicating resend logic per controller instead of calling the paired service issue
  methods.
