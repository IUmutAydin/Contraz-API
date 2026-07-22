package com.founder.userservice.exception.handler;

import com.founder.userservice.exception.error.EmailSendException;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

import static org.springframework.http.HttpStatus.*;

@RestControllerAdvice
@Order
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ExceptionResponse> handleException(MethodArgumentNotValidException exp) {
        Set<String> errors = new HashSet<>();
        exp.getBindingResult().getAllErrors().forEach(error -> errors.add(error.getDefaultMessage()));
        return ResponseEntity.status(BAD_REQUEST).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .validationErrors(errors)
                        .build()
        );
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ExceptionResponse> handleException(HandlerMethodValidationException exp) {
        Set<String> errors = new HashSet<>();
        exp.getAllErrors().forEach(error -> errors.add(error.getDefaultMessage()));
        return ResponseEntity.status(BAD_REQUEST).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .validationErrors(errors)
                        .build()
        );
    }

    @ExceptionHandler(EmailSendException.class)
    public ResponseEntity<ExceptionResponse> handleException(EmailSendException exp) {
        return ResponseEntity.status(INTERNAL_SERVER_ERROR).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorDescription("Failed to send email, please try again")
                        .error(exp.getMessage())
                        .build()
        );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ExceptionResponse> handleException(Exception exp) {
        return ResponseEntity.status(INTERNAL_SERVER_ERROR).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorDescription("Internal error, please contact the admin")
                        .error(exp.getMessage())
                        .build()
        );
    }
}
