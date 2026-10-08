---
name: exception-handler
description: Create global exception handling with custom business error codes, standardized error responses, and @RestControllerAdvice
---

## When to use
When you need to set up global exception handling, create custom exceptions, add business error codes, or add new exception handlers.

## Package Structure

Each service has its own exception handling:

### user-service (com.founder.userservice)
```
exception/
├── error/              # Custom exceptions (ActivationTokenException, UserAlreadyExistsException, etc.)
└── handler/            # UserExceptionHandler (@Order(1)), GlobalExceptionHandler (@Order())
```

### debate-service (com.founder.debateservice)
```
exception/
├── error/              # Custom exceptions (DebateNotFoundException, etc.)
└── handler/            # DebateExceptionHandler (@Order(1)), GlobalExceptionHandler (@Order())
```

## Step-by-Step

### 1. Check for built-in exceptions first

| Built-in Exception | Use Case |
|---|---|
| `LockedException` | Account locked |
| `DisabledException` | Account disabled |
| `BadCredentialsException` | Wrong email/password |
| `UsernameNotFoundException` | User not found by email |
| `MethodArgumentNotValidException` | Validation errors |
| `AccessDeniedException` | Authorization failure |

Only create custom exceptions when no built-in equivalent exists.

### 2. Custom Exception Template

```java
package com.founder.<service>.exception.error;

public class SomeBusinessException extends RuntimeException {
    public SomeBusinessException(String message) {
        super(message);
    }
}
```

### 3. ExceptionResponse DTO

```java
@Getter @Setter @Builder
@AllArgsConstructor @NoArgsConstructor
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

Rules:
- `@JsonInclude(NON_EMPTY)` — null/empty fields omitted
- Always include `timestamp(Instant.now())`
- Not a `record` — uses Lombok `@Builder`

### 4. Domain-Specific Handler (@Order(1))

```java
@RestControllerAdvice
@Order(1)
public class DomainExceptionHandler {

    @ExceptionHandler(SomeBusinessException.class)
    public ResponseEntity<ExceptionResponse> handleException(SomeBusinessException exp) {
        return ResponseEntity
                .status(BAD_REQUEST)
                .body(ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .error(exp.getMessage())
                        .build());
    }
}
```

### 5. Global Catch-All Handler (@Order)

```java
@RestControllerAdvice
@Order
public class GlobalExceptionHandler {

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ExceptionResponse> handleException(Exception exp) {
        return ResponseEntity
                .status(INTERNAL_SERVER_ERROR)
                .body(ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .error(exp.getMessage())
                        .build());
    }
}
```

## Rules

- **Exception grouping:** Domain handlers `@Order(1)`, catch-all `@Order()` (lowest priority)
- Every handler must include `timestamp(Instant.now())`
- Never log sensitive data (passwords, tokens)
- Handler order: Spring resolves most specific match first
