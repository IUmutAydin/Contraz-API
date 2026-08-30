package com.founder.userservice.exception.handler;

import com.founder.userservice.exception.error.UserException;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

import static com.founder.userservice.exception.handler.BusinessErrorCodes.ACCOUNT_DISABLED;
import static com.founder.userservice.exception.handler.BusinessErrorCodes.ACCOUNT_LOCKED;
import static com.founder.userservice.exception.handler.BusinessErrorCodes.BAD_CREDENTIALS;

@RestControllerAdvice
@Order(1)
public class UserExceptionHandler {

    @ExceptionHandler(UserException.class)
    public ResponseEntity<ExceptionResponse> handleUserException(UserException exception) {
        return buildResponse(exception.getErrorCode(), exception);
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ExceptionResponse> handleBadCredentials(BadCredentialsException exception) {
        return buildResponse(BAD_CREDENTIALS, exception);
    }

    @ExceptionHandler(UsernameNotFoundException.class)
    public ResponseEntity<ExceptionResponse> handleUsernameNotFound(UsernameNotFoundException exception) {
        return buildResponse(BAD_CREDENTIALS, exception);
    }

    @ExceptionHandler(DisabledException.class)
    public ResponseEntity<ExceptionResponse> handleDisabled(DisabledException exception) {
        return buildResponse(ACCOUNT_DISABLED, exception);
    }

    @ExceptionHandler(LockedException.class)
    public ResponseEntity<ExceptionResponse> handleLocked(LockedException exception) {
        return buildResponse(ACCOUNT_LOCKED, exception);
    }

    private ResponseEntity<ExceptionResponse> buildResponse(
            BusinessErrorCodes errorCode, RuntimeException exception) {
        return ResponseEntity.status(errorCode.getHttpStatus()).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorCode(errorCode.getCode())
                        .businessErrorDescription(errorCode.getDescription())
                        .error(exception.getMessage())
                        .build()
        );
    }
}
