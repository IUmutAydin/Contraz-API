package com.founder.debateapp.exception.handler;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.core.annotation.Order;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

import static com.founder.debateapp.exception.handler.BusinessErrorCodes.*;

@RestControllerAdvice
@Order
public class GlobalExceptionHandler {

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ExceptionResponse> handleException(DataIntegrityViolationException exp) {
        return ResponseEntity.status(org.springframework.http.HttpStatus.BAD_REQUEST).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorDescription("Data integrity violation")
                        .error(exp.getMostSpecificCause().getMessage())
                        .build()
        );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ExceptionResponse> handleException(MethodArgumentNotValidException exp) {
        Set<String> errors = new HashSet<>();
        exp.getBindingResult().getAllErrors().forEach(error -> errors.add(error.getDefaultMessage()));
        return ResponseEntity.status(org.springframework.http.HttpStatus.BAD_REQUEST).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .validationErrors(errors)
                        .build()
        );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ExceptionResponse> handleException(Exception exp) {
        return ResponseEntity.status(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorDescription("Internal error, please contact the admin")
                        .error(exp.getMessage())
                        .build()
        );
    }
}
