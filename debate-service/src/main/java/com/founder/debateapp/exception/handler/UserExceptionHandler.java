package com.founder.debateapp.exception.handler;

import com.founder.debateapp.exception.error.OperationNotPermittedException;
import com.founder.debateapp.exception.error.user.*;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

import static com.founder.debateapp.exception.handler.BusinessErrorCodes.*;
import static org.springframework.http.HttpStatus.*;

@RestControllerAdvice
@Order(1)
public class UserExceptionHandler {

    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<ExceptionResponse> handleException(UserNotFoundException exp) {
        return ResponseEntity.status(NOT_FOUND).body(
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
        return ResponseEntity.status(BAD_REQUEST).body(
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
        return ResponseEntity.status(BAD_REQUEST).body(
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
        return ResponseEntity.status(BAD_REQUEST).body(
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
        return ResponseEntity.status(BAD_REQUEST).body(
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
        return ResponseEntity.status(BAD_REQUEST).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorCode(PASSWORD_MISMATCH.getCode())
                        .businessErrorDescription(PASSWORD_MISMATCH.getDescription())
                        .error(exp.getMessage())
                        .build()
        );
    }

    @ExceptionHandler(OperationNotPermittedException.class)
    public ResponseEntity<ExceptionResponse> handleException(OperationNotPermittedException exp) {
        return buildResponse(OPERATION_NOT_PERMITTED, exp);
    }

    private ResponseEntity<ExceptionResponse> buildResponse(BusinessErrorCodes code, RuntimeException exp) {
        return ResponseEntity.status(code.getHttpStatus()).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorCode(code.getCode())
                        .businessErrorDescription(code.getDescription())
                        .error(exp.getMessage())
                        .build()
        );
    }
}
