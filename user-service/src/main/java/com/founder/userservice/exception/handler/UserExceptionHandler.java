package com.founder.userservice.exception.handler;

import com.founder.userservice.exception.error.*;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

import static com.founder.userservice.exception.handler.BusinessErrorCodes.*;

@RestControllerAdvice
@Order(1)
public class UserExceptionHandler {

    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<ExceptionResponse> handleException(UserNotFoundException exp) {
        return ResponseEntity.status(USER_NOT_FOUND.getHttpStatus()).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorCode(USER_NOT_FOUND.getCode())
                        .businessErrorDescription(USER_NOT_FOUND.getDescription())
                        .error(exp.getMessage())
                        .build()
        );
    }

    @ExceptionHandler(UserAlreadyExistsException.class)
    public ResponseEntity<ExceptionResponse> handleException(UserAlreadyExistsException exp) {
        return ResponseEntity.status(USER_ALREADY_EXISTS.getHttpStatus()).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorCode(USER_ALREADY_EXISTS.getCode())
                        .businessErrorDescription(USER_ALREADY_EXISTS.getDescription())
                        .error(exp.getMessage())
                        .build()
        );
    }

    @ExceptionHandler(AccountAlreadyActivatedException.class)
    public ResponseEntity<ExceptionResponse> handleException(AccountAlreadyActivatedException exp) {
        return ResponseEntity.status(ACCOUNT_ALREADY_ACTIVATED.getHttpStatus()).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorCode(ACCOUNT_ALREADY_ACTIVATED.getCode())
                        .businessErrorDescription(ACCOUNT_ALREADY_ACTIVATED.getDescription())
                        .error(exp.getMessage())
                        .build()
        );
    }

    @ExceptionHandler(ActivationTokenException.class)
    public ResponseEntity<ExceptionResponse> handleException(ActivationTokenException exp) {
        return ResponseEntity.status(ACTIVATION_TOKEN_INVALID.getHttpStatus()).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorCode(ACTIVATION_TOKEN_INVALID.getCode())
                        .businessErrorDescription(ACTIVATION_TOKEN_INVALID.getDescription())
                        .error(exp.getMessage())
                        .build()
        );
    }

    @ExceptionHandler(IncorrectPasswordException.class)
    public ResponseEntity<ExceptionResponse> handleException(IncorrectPasswordException exp) {
        return ResponseEntity.status(INCORRECT_PASSWORD.getHttpStatus()).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorCode(INCORRECT_PASSWORD.getCode())
                        .businessErrorDescription(INCORRECT_PASSWORD.getDescription())
                        .error(exp.getMessage())
                        .build()
        );
    }

    @ExceptionHandler(PasswordMismatchException.class)
    public ResponseEntity<ExceptionResponse> handleException(PasswordMismatchException exp) {
        return ResponseEntity.status(PASSWORD_MISMATCH.getHttpStatus()).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorCode(PASSWORD_MISMATCH.getCode())
                        .businessErrorDescription(PASSWORD_MISMATCH.getDescription())
                        .error(exp.getMessage())
                        .build()
        );
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ExceptionResponse> handleException(BadCredentialsException exp) {
        return ResponseEntity.status(BAD_CREDENTIALS.getHttpStatus()).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorCode(BAD_CREDENTIALS.getCode())
                        .businessErrorDescription(BAD_CREDENTIALS.getDescription())
                        .error(exp.getMessage())
                        .build()
        );
    }

    @ExceptionHandler(DisabledException.class)
    public ResponseEntity<ExceptionResponse> handleException(DisabledException exp) {
        return ResponseEntity.status(ACCOUNT_DISABLED.getHttpStatus()).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorCode(ACCOUNT_DISABLED.getCode())
                        .businessErrorDescription(ACCOUNT_DISABLED.getDescription())
                        .error(exp.getMessage())
                        .build()
        );
    }

    @ExceptionHandler(LockedException.class)
    public ResponseEntity<ExceptionResponse> handleException(LockedException exp) {
        return ResponseEntity.status(ACCOUNT_LOCKED.getHttpStatus()).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorCode(ACCOUNT_LOCKED.getCode())
                        .businessErrorDescription(ACCOUNT_LOCKED.getDescription())
                        .error(exp.getMessage())
                        .build()
        );
    }

    @ExceptionHandler(RefreshTokenException.class)
    public ResponseEntity<ExceptionResponse> handleException(RefreshTokenException exp) {
        return ResponseEntity.status(REFRESH_TOKEN_INVALID.getHttpStatus()).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorCode(REFRESH_TOKEN_INVALID.getCode())
                        .businessErrorDescription(REFRESH_TOKEN_INVALID.getDescription())
                        .error(exp.getMessage())
                        .build()
        );
    }

    @ExceptionHandler(SelfSocialInteractionException.class)
    public ResponseEntity<ExceptionResponse> handleException(SelfSocialInteractionException exp) {
        return ResponseEntity.status(SELF_SOCIAL_INTERACTION.getHttpStatus()).body(
                ExceptionResponse.builder().timestamp(Instant.now())
                        .businessErrorCode(SELF_SOCIAL_INTERACTION.getCode())
                        .businessErrorDescription(SELF_SOCIAL_INTERACTION.getDescription())
                        .error(exp.getMessage()).build());
    }

    @ExceptionHandler(BlockedUserInteractionException.class)
    public ResponseEntity<ExceptionResponse> handleException(BlockedUserInteractionException exp) {
        return ResponseEntity.status(BLOCKED_USER_INTERACTION.getHttpStatus()).body(
                ExceptionResponse.builder().timestamp(Instant.now())
                        .businessErrorCode(BLOCKED_USER_INTERACTION.getCode())
                        .businessErrorDescription(BLOCKED_USER_INTERACTION.getDescription())
                        .error(exp.getMessage()).build());
    }
}
