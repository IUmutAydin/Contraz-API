---
name: email-service
description: Send verification/notification emails using Thymeleaf templates and activation tokens (user-service only)
---

## When to use
When you need to send an email that requires a verification code (activation, email change, password change, etc.) or a notification email.

**Note:** This skill applies to **user-service only** (`com.founder.userservice`).

## Architecture Overview

```
Controller → Service → EmailService.sendEmail()
                ↓            ↓
         TokenRepository  SpringTemplateEngine → Thymeleaf HTML template
```

### Key Components

| Component | Location | Purpose |
|-----------|----------|---------|
| `EmailService` | `service/EmailService.java` | Sends emails via JavaMailSender + Thymeleaf |
| `Token` entity | `entity/user/Token.java` | Stores verification codes (UUID, 24h expiry) |
| `TokenRepository` | `repository/user/TokenRepository.java` | `findByTokenAndTypeAndStatus()` |
| Templates | `resources/templates/<name>.html` | Thymeleaf HTML email templates |

## Token Entity Fields

| Field | Type | Description |
|-------|------|-------------|
| `id` | Integer | Auto-generated |
| `token` | String | UUID string |
| `type` | TokenType | ACTIVATION enum value |
| `status` | TokenStatus | PENDING, USED, EXPIRED |
| `createdAt` | Instant | Token creation time |
| `expiresAt` | Instant | Expiry (24h after creation) |
| `validatedAt` | Instant | Set when token is used |
| `user` | User | Owner (ManyToOne, LAZY) |

## Step-by-step: Adding a New Email Flow

### 1. Create Thymeleaf email template

Location: `src/main/resources/templates/<name>.html`

Template variables: `${username}`, `${activation_code}`

### 2. Generate and save a token in your service

```java
String activationToken = UUID.randomUUID().toString();
Token token = Token.builder()
        .token(activationToken)
        .type(TokenType.ACTIVATION)
        .status(TokenStatus.PENDING)
        .createdAt(Instant.now())
        .expiresAt(Instant.now().plusSeconds(86400))
        .user(user)
        .build();
tokenRepository.save(token);
```

### 3. Send the email

```java
emailService.sendActivationEmail(user.getEmail(), activationToken);
```

### 4. Verify the token (confirmation endpoint)

```java
Token activationToken = tokenRepository.findByTokenAndTypeAndStatus(token, TokenType.ACTIVATION, TokenStatus.PENDING)
        .orElseThrow(() -> new ActivationTokenException("Invalid activation token"));

if (activationToken.getExpiresAt().isBefore(Instant.now())) {
    activationToken.setStatus(TokenStatus.EXPIRED);
    tokenRepository.save(activationToken);
    throw new ActivationTokenException("Activation token has expired");
}
```

### 5. Controller pattern (two-step)

```java
// Step 1: Request — validates password, generates token, sends email
@PostMapping("/me/change-xxx")
public ResponseEntity<Void> requestChange(
        @AuthenticationPrincipal UserPrincipal currentUser,
        @RequestBody @Valid YourRequest request) {
    service.requestChange(currentUser.id(), request);
    return ResponseEntity.ok().build();
}

// Step 2: Confirm via token
@PostMapping("/me/confirm-xxx")
public ResponseEntity<Void> confirmChange(@RequestBody @Valid ConfirmRequest request) {
    service.confirmChange(request);
    return ResponseEntity.ok().build();
}
```

## Rules

- Token expiry: **24 hours** (`Instant.now().plusSeconds(86400)`)
- Token format: **UUID** (not 6-digit code)
- Every email flow is **two-step**: request (sends email) → confirm (validates token)
- Use `ActivationTokenException` for invalid/expired tokens
- MailDev is available in Docker for local testing (port 1080)
