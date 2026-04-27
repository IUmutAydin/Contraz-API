package com.founder.debateapp.exception.handler;

import com.founder.debateapp.exception.error.AccountAlreadyActivatedException;
import com.founder.debateapp.exception.error.ActivationTokenException;
import com.founder.debateapp.exception.error.IncorrectPasswordException;
import com.founder.debateapp.exception.error.OperationNotPermittedException;
import com.founder.debateapp.exception.error.PasswordMismatchException;
import com.founder.debateapp.exception.error.UserAlreadyExistsException;
import com.founder.debateapp.exception.error.UserNotFoundException;
import org.springframework.dao.DataIntegrityViolationException;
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

import static com.founder.debateapp.exception.handler.BusinessErrorCodes.ACCOUNT_ALREADY_ACTIVATED;
import static com.founder.debateapp.exception.handler.BusinessErrorCodes.ACCOUNT_DISABLED;
import static com.founder.debateapp.exception.handler.BusinessErrorCodes.ACCOUNT_LOCKED;
import static com.founder.debateapp.exception.handler.BusinessErrorCodes.ACTIVATION_TOKEN_INVALID;
import static com.founder.debateapp.exception.handler.BusinessErrorCodes.BAD_CREDENTIALS;
import static com.founder.debateapp.exception.handler.BusinessErrorCodes.DUPLICATE_EMAIL;
import static com.founder.debateapp.exception.handler.BusinessErrorCodes.INCORRECT_PASSWORD;
import static com.founder.debateapp.exception.handler.BusinessErrorCodes.PASSWORD_MISMATCH;
import static com.founder.debateapp.exception.handler.BusinessErrorCodes.USER_ALREADY_EXISTS;
import static com.founder.debateapp.exception.handler.BusinessErrorCodes.USER_NOT_FOUND;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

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

    @ExceptionHandler(ActivationTokenException.class)
    public ResponseEntity<ExceptionResponse> handleException(ActivationTokenException exp) {
        return ResponseEntity
                .status(BAD_REQUEST)
                .body(
                        ExceptionResponse.builder()
                                .timestamp(Instant.now())
                                .businessErrorCode(ACTIVATION_TOKEN_INVALID.getCode())
                                .businessErrorDescription(ACTIVATION_TOKEN_INVALID.getDescription())
                                .error(exp.getMessage())
                                .build()
                );
    }

    @ExceptionHandler(OperationNotPermittedException.class)
    public ResponseEntity<ExceptionResponse> handleException(OperationNotPermittedException exp) {
        return ResponseEntity
                .status(BAD_REQUEST)
                .body(
                        ExceptionResponse.builder()
                                .timestamp(Instant.now())
                                .error(exp.getMessage())
                                .build()
                );
    }

    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<ExceptionResponse> handleException(UserNotFoundException exp) {
        return ResponseEntity
                .status(NOT_FOUND)
                .body(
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
        return ResponseEntity
                .status(BAD_REQUEST)
                .body(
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
        return ResponseEntity
                .status(BAD_REQUEST)
                .body(
                        ExceptionResponse.builder()
                                .timestamp(Instant.now())
                                .businessErrorCode(ACCOUNT_ALREADY_ACTIVATED.getCode())
                                .businessErrorDescription(ACCOUNT_ALREADY_ACTIVATED.getDescription())
                                .error(exp.getMessage())
                                .build()
                );
    }

    @ExceptionHandler(PasswordMismatchException.class)
    public ResponseEntity<ExceptionResponse> handleException(PasswordMismatchException exp) {
        return ResponseEntity
                .status(BAD_REQUEST)
                .body(
                        ExceptionResponse.builder()
                                .timestamp(Instant.now())
                                .businessErrorCode(PASSWORD_MISMATCH.getCode())
                                .businessErrorDescription(PASSWORD_MISMATCH.getDescription())
                                .error(exp.getMessage())
                                .build()
                );
    }

    @ExceptionHandler(IncorrectPasswordException.class)
    public ResponseEntity<ExceptionResponse> handleException(IncorrectPasswordException exp) {
        return ResponseEntity
                .status(BAD_REQUEST)
                .body(
                        ExceptionResponse.builder()
                                .timestamp(Instant.now())
                                .businessErrorCode(INCORRECT_PASSWORD.getCode())
                                .businessErrorDescription(INCORRECT_PASSWORD.getDescription())
                                .error(exp.getMessage())
                                .build()
                );
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ExceptionResponse> handleException(DataIntegrityViolationException exp) {
        return ResponseEntity
                .status(BAD_REQUEST)
                .body(
                        ExceptionResponse.builder()
                                .timestamp(Instant.now())
                                .businessErrorCode(DUPLICATE_EMAIL.getCode())
                                .businessErrorDescription(DUPLICATE_EMAIL.getDescription())
                                .error(exp.getMostSpecificCause().getMessage())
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
