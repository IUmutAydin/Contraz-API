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

import static org.springframework.http.HttpStatus.*;

@RestControllerAdvice
@Order(1)
public class UserExceptionHandler {

    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<ExceptionResponse> handleException(UserNotFoundException exp) {
        return ResponseEntity.status(NOT_FOUND).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorCode(307)
                        .businessErrorDescription("User not found")
                        .error(exp.getMessage())
                        .build()
        );
    }

    @ExceptionHandler(UserAlreadyExistsException.class)
    public ResponseEntity<ExceptionResponse> handleException(UserAlreadyExistsException exp) {
        return ResponseEntity.status(CONFLICT).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorCode(309)
                        .businessErrorDescription("User already exists")
                        .error(exp.getMessage())
                        .build()
        );
    }

    @ExceptionHandler(AccountAlreadyActivatedException.class)
    public ResponseEntity<ExceptionResponse> handleException(AccountAlreadyActivatedException exp) {
        return ResponseEntity.status(BAD_REQUEST).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorCode(310)
                        .businessErrorDescription("Account is already activated")
                        .error(exp.getMessage())
                        .build()
        );
    }

    @ExceptionHandler(ActivationTokenException.class)
    public ResponseEntity<ExceptionResponse> handleException(ActivationTokenException exp) {
        return ResponseEntity.status(BAD_REQUEST).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorCode(305)
                        .businessErrorDescription("Activation token is invalid")
                        .error(exp.getMessage())
                        .build()
        );
    }

    @ExceptionHandler(IncorrectPasswordException.class)
    public ResponseEntity<ExceptionResponse> handleException(IncorrectPasswordException exp) {
        return ResponseEntity.status(BAD_REQUEST).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorCode(312)
                        .businessErrorDescription("Current password is incorrect")
                        .error(exp.getMessage())
                        .build()
        );
    }

    @ExceptionHandler(PasswordMismatchException.class)
    public ResponseEntity<ExceptionResponse> handleException(PasswordMismatchException exp) {
        return ResponseEntity.status(BAD_REQUEST).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorCode(311)
                        .businessErrorDescription("Password confirmation does not match")
                        .error(exp.getMessage())
                        .build()
        );
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ExceptionResponse> handleException(BadCredentialsException exp) {
        return ResponseEntity.status(UNAUTHORIZED).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorCode(304)
                        .businessErrorDescription("Login and / or Password is incorrect")
                        .error(exp.getMessage())
                        .build()
        );
    }

    @ExceptionHandler(DisabledException.class)
    public ResponseEntity<ExceptionResponse> handleException(DisabledException exp) {
        return ResponseEntity.status(FORBIDDEN).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorCode(314)
                        .businessErrorDescription("Account is disabled")
                        .error(exp.getMessage())
                        .build()
        );
    }

    @ExceptionHandler(LockedException.class)
    public ResponseEntity<ExceptionResponse> handleException(LockedException exp) {
        return ResponseEntity.status(FORBIDDEN).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorCode(315)
                        .businessErrorDescription("Account is locked")
                        .error(exp.getMessage())
                        .build()
        );
    }

    @ExceptionHandler(RefreshTokenException.class)
    public ResponseEntity<ExceptionResponse> handleException(RefreshTokenException exp) {
        return ResponseEntity.status(UNAUTHORIZED).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorCode(313)
                        .businessErrorDescription("Refresh token is invalid or expired")
                        .error(exp.getMessage())
                        .build()
        );
    }
}
