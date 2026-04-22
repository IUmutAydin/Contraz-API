---
name: exception-handler
description: Create global exception handling with custom business error codes, standardized error responses, and @RestControllerAdvice
---

## When to use
When you need to set up global exception handling, create custom exceptions, add business error codes, or add new exception handlers to the existing GlobalExceptionHandler.

## Package Structure

```
src/main/java/com/founder/debateapp/exception/
├── error/                          # Custom exception classes
│   └── OperationNotPermittedException.java
├── handler/                        # Global handler + response DTOs
│   ├── BusinessErrorCodes.java     # Enum: predefined business errors
│   ├── ExceptionResponse.java      # Standardized error response DTO
│   └── GlobalExceptionHandler.java # @RestControllerAdvice
```

**Rules:**
- `exception/error/` — only truly custom exception classes that don't exist in Spring/Java
- `exception/handler/` — BusinessErrorCodes, ExceptionResponse, GlobalExceptionHandler
- Never create a custom exception if a built-in one already serves the purpose

## Step-by-Step

### 1. Check for built-in exceptions first

Before creating any custom exception, check if Spring Security or Spring Framework already provides it:

| Built-in Exception | Package | Use Case |
|---|---|---|
| `LockedException` | `org.springframework.security.authentication` | Account locked |
| `DisabledException` | `org.springframework.security.authentication` | Account disabled |
| `BadCredentialsException` | `org.springframework.security.authentication` | Wrong email/password |
| `UsernameNotFoundException` | `org.springframework.security.core.userdetails` | User not found by email |
| `MessagingException` | `jakarta.mail` | Email sending failure |
| `MethodArgumentNotValidException` | `org.springframework.web.bind` | Validation errors |
| `AccessDeniedException` | `org.springframework.security` | Authorization failure |

**Only create custom exceptions** when no built-in equivalent exists. Examples:
- `ActivationTokenException` — activation-specific business logic (expired, already used, invalid)
- `OperationNotPermittedException` — generic business rule violation

Custom exceptions extend `RuntimeException`:

```java
package com.founder.debateapp.exception.error;

public class ActivationTokenException extends RuntimeException {
    public ActivationTokenException(String message) {
        super(message);
    }
}
```

### 2. Scan codebase for potential errors

Before writing `BusinessErrorCodes`, scan the codebase to find all current and potential error scenarios:

1. **Search for `throw new`** — find all exception usages in services
2. **Search for `.orElseThrow`** — find all "not found" scenarios
3. **Search for business logic conditions** — expired tokens, disabled accounts, duplicate emails, etc.
4. **Check AGENTS.md** — review "Bilinen Buglar" for planned error scenarios

Based on findings, define enum instances. Each code gets:
- Unique numeric code (300+ range for business errors)
- `HttpStatus` mapping
- Human-readable description

### 3. BusinessErrorCodes enum

Location: `src/main/java/com/founder/debateapp/exception/handler/BusinessErrorCodes.java`

```java
package com.founder.debateapp.exception.handler;

import lombok.Getter;
import org.springframework.http.HttpStatus;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.NOT_IMPLEMENTED;

public enum BusinessErrorCodes {

    NO_CODE(0, NOT_IMPLEMENTED, "No code"),
    INCORRECT_CURRENT_PASSWORD(300, BAD_REQUEST, "Current password is incorrect"),
    NEW_PASSWORD_DOES_NOT_MATCH(301, BAD_REQUEST, "The new password does not match"),
    ACCOUNT_LOCKED(302, FORBIDDEN, "User account is locked"),
    ACCOUNT_DISABLED(303, FORBIDDEN, "User account is disabled"),
    BAD_CREDENTIALS(304, FORBIDDEN, "Login and / or Password is incorrect"),
    ;

    @Getter
    private final int code;
    @Getter
    private final String description;
    @Getter
    private final HttpStatus httpStatus;

    BusinessErrorCodes(int code, HttpStatus httpStatus, String description) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.description = description;
    }
}
```

**Rules:**
- Code `0` reserved for `NO_CODE` (fallback)
- Codes `300+` for business errors — sequential assignment
- Codes `100-299` reserved for future use
- Use `static import` for `HttpStatus` in enum body
- Language: **Turkish descriptions** are NOT used here — keep English for API consistency
- When adding new codes, scan for the next available number

### 4. ExceptionResponse DTO

Location: `src/main/java/com/founder/debateapp/exception/handler/ExceptionResponse.java`

```java
package com.founder.debateapp.exception.handler;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.Map;
import java.util.Set;

@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public class ExceptionResponse {

    private Instant timestamp;
    private Integer businessErrorCode;
    private String businessErrorDescription;
    private String error;
    private Set<String> validationErrors;
    private Map<String, String> errors;
}
```

**Fields:**
| Field | Type | Purpose |
|-------|------|---------|
| `timestamp` | `Instant` | When the error occurred |
| `businessErrorCode` | `Integer` | Numeric code from `BusinessErrorCodes` |
| `businessErrorDescription` | `String` | Human-readable description from enum |
| `error` | `String` | Exception message |
| `validationErrors` | `Set<String>` | Jakarta Validation error messages |
| `errors` | `Map<String, String>` | Field-level error map (field → message) |

**Rules:**
- `@JsonInclude(NON_EMPTY)` — null/empty fields are omitted from JSON
- Always include `timestamp` in responses — set to `Instant.now()`
- Not a `record` — uses Lombok `@Builder` for flexible construction

### 5. GlobalExceptionHandler

Location: `src/main/java/com/founder/debateapp/exception/handler/GlobalExceptionHandler.java`

```java
package com.founder.debateapp.exception.handler;

import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

import static com.founder.debateapp.exception.handler.BusinessErrorCodes.*;
import static org.springframework.http.HttpStatus.*;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(LockedException.class)
    public ResponseEntity<ExceptionResponse> handleException(LockedException exp) {
        return ResponseEntity
                .status(UNAUTHORIZED)
                .body(
                        ExceptionResponse.builder()
                                .timestamp(Instant.now())
                                .businessErrorCode(ACCOUNT_LOCKED.getCode())
                                .businessErrorDescription(ACCOUNT_LOCKED.getDescription())
                                .error(exp.getMessage())
                                .build()
                );
    }

    @ExceptionHandler(DisabledException.class)
    public ResponseEntity<ExceptionResponse> handleException(DisabledException exp) {
        return ResponseEntity
                .status(UNAUTHORIZED)
                .body(
                        ExceptionResponse.builder()
                                .timestamp(Instant.now())
                                .businessErrorCode(ACCOUNT_DISABLED.getCode())
                                .businessErrorDescription(ACCOUNT_DISABLED.getDescription())
                                .error(exp.getMessage())
                                .build()
                );
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ExceptionResponse> handleException(BadCredentialsException exp) {
        return ResponseEntity
                .status(UNAUTHORIZED)
                .body(
                        ExceptionResponse.builder()
                                .timestamp(Instant.now())
                                .businessErrorCode(BAD_CREDENTIALS.getCode())
                                .businessErrorDescription(BAD_CREDENTIALS.getDescription())
                                .error(exp.getMessage())
                                .build()
                );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ExceptionResponse> handleMethodArgumentNotValidException(MethodArgumentNotValidException exp) {
        Set<String> errors = new HashSet<>();
        exp.getBindingResult().getAllErrors()
                .forEach(error -> {
                    var errorMessage = error.getDefaultMessage();
                    errors.add(errorMessage);
                });

        return ResponseEntity
                .status(BAD_REQUEST)
                .body(
                        ExceptionResponse.builder()
                                .timestamp(Instant.now())
                                .validationErrors(errors)
                                .build()
                );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ExceptionResponse> handleException(Exception exp) {
        return ResponseEntity
                .status(INTERNAL_SERVER_ERROR)
                .body(
                        ExceptionResponse.builder()
                                .timestamp(Instant.now())
                                .businessErrorDescription("Internal error, please contact the admin")
                                .error(exp.getMessage())
                                .build()
                );
    }
}
```

**Rules:**
- Every handler must include `timestamp(Instant.now())`
- Use `static import` for `BusinessErrorCodes` constants and `HttpStatus`
- Built-in exceptions (`LockedException`, `DisabledException`, `BadCredentialsException`) use `UNAUTHORIZED` status
- Validation errors → `BAD_REQUEST` with `validationErrors` set
- Catch-all `Exception.class` handler → `INTERNAL_SERVER_ERROR`
- Custom exceptions → map to appropriate `BusinessErrorCodes` entry or use `error` field only
- Handler order doesn't matter — Spring resolves most specific match
- **Never log sensitive data** (passwords, tokens) in exception messages

### 6. Update existing services

After creating the handler, scan for `IllegalStateException` and `RuntimeException` usages in services and replace them:

| Current | Replace With |
|---------|-------------|
| `new IllegalStateException("User not found")` | `new UsernameNotFoundException("User not found")` |
| `new IllegalStateException("User role not found")` | `new IllegalStateException("User role not found")` (keep — this is a startup/config error) |
| `new IllegalStateException("Invalid token")` | `new ActivationTokenException("Invalid token")` |
| `new RuntimeException("Token has expired")` | `new ActivationTokenException("Token has expired")` |

**Ask user before replacing** — show the proposed replacements and get confirmation.

### 7. Adding new error codes (future)

When adding new error codes to `BusinessErrorCodes`:

1. Scan for next available code number (highest + 1)
2. Add the enum constant
3. Create a handler method in `GlobalExceptionHandler` if a custom exception is needed
4. Follow the same builder pattern in the handler

