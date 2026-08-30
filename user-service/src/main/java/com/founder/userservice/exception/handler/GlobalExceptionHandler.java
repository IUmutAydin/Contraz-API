package com.founder.userservice.exception.handler;

import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.Instant;
import java.util.Set;

import static com.founder.userservice.exception.handler.BusinessErrorCodes.DATA_INTEGRITY_ERROR;
import static com.founder.userservice.exception.handler.BusinessErrorCodes.INTERNAL_ERROR;
import static com.founder.userservice.exception.handler.BusinessErrorCodes.VALIDATION_ERROR;

@Slf4j
@RestControllerAdvice
@Order
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ExceptionResponse> handleMethodArgumentNotValid(MethodArgumentNotValidException exception) {
        var errors = exception.getBindingResult().getAllErrors().stream()
                .map(error -> error.getDefaultMessage())
                .collect(java.util.stream.Collectors.toSet());
        return validationResponse(errors);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ExceptionResponse> handleMethodValidation(HandlerMethodValidationException exception) {
        var errors = exception.getAllErrors().stream()
                .map(error -> error.getDefaultMessage())
                .collect(java.util.stream.Collectors.toSet());
        return validationResponse(errors);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ExceptionResponse> handleConstraintViolation(ConstraintViolationException exception) {
        var errors = exception.getConstraintViolations().stream()
                .map(violation -> violation.getPropertyPath() + ": " + violation.getMessage())
                .collect(java.util.stream.Collectors.toSet());
        return validationResponse(errors);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ExceptionResponse> handleTypeMismatch(MethodArgumentTypeMismatchException exception) {
        return validationResponse(Set.of("Invalid value for parameter: " + exception.getName()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ExceptionResponse> handleUnreadableMessage(HttpMessageNotReadableException exception) {
        return validationResponse(Set.of("Request body is invalid"));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ExceptionResponse> handleDataIntegrity(DataIntegrityViolationException exception) {
        return buildResponse(DATA_INTEGRITY_ERROR, DATA_INTEGRITY_ERROR.getDescription(), null);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ExceptionResponse> handleUnexpected(Exception exception) {
        log.error("Unhandled user service exception", exception);
        return buildResponse(INTERNAL_ERROR, INTERNAL_ERROR.getDescription(), null);
    }

    private ResponseEntity<ExceptionResponse> validationResponse(Set<String> errors) {
        return buildResponse(VALIDATION_ERROR, VALIDATION_ERROR.getDescription(), errors);
    }

    private ResponseEntity<ExceptionResponse> buildResponse(
            BusinessErrorCodes errorCode, String message, Set<String> validationErrors) {
        return ResponseEntity.status(errorCode.getHttpStatus()).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorCode(errorCode.getCode())
                        .businessErrorDescription(errorCode.getDescription())
                        .error(message)
                        .validationErrors(validationErrors)
                        .build()
        );
    }
}
