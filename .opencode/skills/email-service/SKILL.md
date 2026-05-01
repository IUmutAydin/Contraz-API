---
name: email-service
description: Send verification/c notification emails using Thymeleaf templates and activation tokens
---

## When to use
When you need to send an email that requires a verification code (activation, email change, password change, etc.) or a notification email.

## Architecture Overview

```
Controller → Service → EmailService.sendEmail()
                ↓            ↓
         TokenRepository  SpringTemplateEngine → Thymeleaf HTML template
```

### Key Components

| Component | Location | Purpose |
|-----------|----------|---------|
| `EmailService` | `service/email/EmailService.java` | Sends emails via JavaMailSender + Thymeleaf |
| `EmailTemplateName` | `service/email/EmailTemplateName.java` | Enum mapping template names |
| `Token` entity | `entity/user/Token.java` | Stores verification codes (6-digit, 10 min expiry) |
| `TokenRepository` | `repository/user/TokenRepository.java` | `findByToken(String)` |
| Templates | `resources/templates/<name>.html` | Thymeleaf HTML email templates |

## Step-by-step: Adding a New Email Flow

### 1. Add EmailTemplateName enum value

Location: `src/main/java/com/founder/debateapp/service/email/EmailTemplateName.java`

```java
public enum EmailTemplateName {
    ACTIVATE_ACCOUNT("activate_account"),
    EMAIL_CHANGE("email_change"),
    PASSWORD_CHANGE("password_change"),
    YOUR_NEW_TEMPLATE("your_new_template");

    private final String name;
}
```

Enum value name = UPPER_SNAKE_CASE, constructor arg = template file name without `.html`.

### 2. Create Thymeleaf email template

Location: `src/main/resources/templates/<your_new_template>.html`

Required Thymeleaf variables available in all templates:
- `${username}` — user's first name
- `${activation_code}` — 6-digit verification code

Follow the existing template structure (activate_account.html) for consistent styling:

```html
<!DOCTYPE html>
<html xmlns:th="http://www.thymeleaf.org">
<head>
    <meta charset="UTF-8"/>
    <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
    <title>Title</title>
</head>
<body style="margin: 0; padding: 0; background-color: #f4f4f7; font-family: Arial, sans-serif;">
<table role="presentation" width="100%" cellspacing="0" cellpadding="0" border="0"
       style="background-color: #f4f4f7; padding: 32px 0;">
    <tr>
        <td align="center">
            <table role="presentation" width="600" cellspacing="0" cellpadding="0" border="0"
                   style="background-color: #ffffff; border-radius: 8px; overflow: hidden;
                          box-shadow: 0 2px 8px rgba(0,0,0,0.05);">
                <!-- Header -->
                <tr>
                    <td align="center" style="background-color: #1a1a2e; padding: 32px 24px;">
                        <h1 style="margin: 0; color: #ffffff; font-size: 24px; font-weight: 700;">
                            Debate App
                        </h1>
                    </td>
                </tr>
                <!-- Body -->
                <tr>
                    <td style="padding: 40px 32px;">
                        <p style="margin: 0 0 8px; font-size: 20px; color: #1a1a2e; font-weight: 600;">
                            Hello, <span th:text="${username}">User</span>!
                        </p>
                        <p style="margin: 0 0 24px; font-size: 15px; color: #555555; line-height: 1.6;">
                            Your message here.
                        </p>
                        <!-- Code block -->
                        <table role="presentation" width="100%" cellspacing="0" cellpadding="0" border="0">
                            <tr>
                                <td align="center" style="padding: 24px 0;">
                                    <div style="display: inline-block; background-color: #f0f0f5;
                                                border-radius: 8px; padding: 16px 40px;">
                                        <span style="font-size: 32px; font-weight: 700;
                                                     letter-spacing: 8px; color: #1a1a2e;"
                                              th:text="${activation_code}">000000</span>
                                    </div>
                                </td>
                            </tr>
                        </table>
                        <p style="margin: 24px 0 0; font-size: 14px; color: #555555; line-height: 1.6;">
                            This code expires in <strong>10 minutes</strong>.
                            Do not share it with anyone.
                        </p>
                    </td>
                </tr>
                <!-- Footer -->
                <tr>
                    <td style="background-color: #f9f9fb; padding: 20px 32px; text-align: center;">
                        <p style="margin: 0; font-size: 12px; color: #999999;">
                            If you did not request this, you can safely ignore this email.
                        </p>
                    </td>
                </tr>
            </table>
        </td>
    </tr>
</table>
</body>
</html>
```

Template language: **English**.

### 3. Generate and save a token in your service

```java
private String generateAndSaveToken(User user) {
    String generatedToken = generateActivationCode(6);

    var token = Token.builder()
            .token(generatedToken)
            .createdAt(LocalDateTime.now())
            .expiresAt(LocalDateTime.now().plusMinutes(10))
            .user(user)
            .build();

    tokenRepository.save(token);
    return generatedToken;
}

private String generateActivationCode(int length) {
    StringBuilder codeBuilder = new StringBuilder();
    var sr = new SecureRandom();
    for (int i = 0; i < length; i++) {
        codeBuilder.append(Integer.toString(sr.nextInt(0, 10)));
    }
    return codeBuilder.toString();
}
```

### 4. Send the email

```java
emailService.sendEmail(
        user.getEmail(),
        user.getFirstName(),
        EmailTemplateName.YOUR_NEW_TEMPLATE,
        generatedToken,
        "Email Subject"
);
```

### 5. Verify the token (confirmation endpoint)

```java
var token = tokenRepository.findByToken(code)
        .orElseThrow(() -> new ActivationTokenException("Invalid verification code"));

if (token.getExpiresAt().isBefore(LocalDateTime.now())) {
    throw new ActivationTokenException("Verification code has expired");
}

if (!token.getUser().getId().equals(user.getId())) {
    throw new ActivationTokenException("Verification code does not belong to this user");
}

token.setValidatedAt(LocalDateTime.now());
tokenRepository.save(token);
```

### 6. Controller pattern

Request flow uses two endpoints:

```java
// Step 1: Request — validates password, generates token, sends email
@PostMapping("/me/change-xxx")
public ResponseEntity<Void> requestChange(
        @AuthenticationPrincipal User currentUser,
        @RequestBody @Valid YourRequest request
) throws MessagingException {
    service.requestChange(currentUser.getId(), request);
    return ResponseEntity.ok().build();
}

// Step 2: Confirm via query param (like activate-account?token=)
@GetMapping("/me/confirm-xxx")
public ResponseEntity<?> confirmChange(
        @AuthenticationPrincipal User currentUser,
        @RequestParam String code,
        @RequestParam String /* additional param */
) {
    return ResponseEntity.ok(service.confirmChange(currentUser.getId(), code, ...));
}
```

## Token Entity Fields

| Field | Type | Description |
|-------|------|-------------|
| `id` | Integer | Auto-generated |
| `token` | String | 6-digit code |
| `createdAt` | LocalDateTime | Token creation time |
| `expiresAt` | LocalDateTime | Expiry (10 min after creation) |
| `validatedAt` | LocalDateTime | Set when token is used |
| `user` | User | Owner of the token (ManyToOne, LAZY) |

## Rules

- Token expiry: **10 minutes** (`LocalDateTime.now().plusMinutes(10)`)
- Token length: **6 digits** (numeric only, via `SecureRandom`)
- Every email flow is **two-step**: request (sends email) → confirm (validates code)
- Password verification is **required** before sending any sensitive change email
- Both `EmailChangeRequest` and `PasswordChangeRequest` include `currentPassword` + `confirmPassword` fields
- `confirmPassword` must match the relevant field (`currentPassword` for email, `newPassword` for password)
- Use `ActivationTokenException` for invalid/expired tokens
- Use `OperationNotPermittedException` for business rule violations
- Template styling must follow the existing design system (colors, fonts, layout)
- `EmailService.sendEmail()` uses `from: idrisumutaydin@gmail.com`
- MailDev is available in Docker for local testing (port 1080)
