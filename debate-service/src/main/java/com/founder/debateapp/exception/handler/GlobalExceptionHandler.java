package com.founder.debateapp.exception.handler;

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

import java.util.Set;

import static com.founder.debateapp.exception.handler.BusinessErrorCodes.CLUB_NOT_FOUND;
import static com.founder.debateapp.exception.handler.BusinessErrorCodes.DATA_INTEGRITY_ERROR;
import static com.founder.debateapp.exception.handler.BusinessErrorCodes.INTERNAL_ERROR;
import static com.founder.debateapp.exception.handler.BusinessErrorCodes.VALIDATION_ERROR;

@Slf4j
@RestControllerAdvice
@Order
public class GlobalExceptionHandler {

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ExceptionResponse> handleDataIntegrity(DataIntegrityViolationException exception) {
        if (isClubForeignKeyViolation(exception)) {
            return buildResponse(CLUB_NOT_FOUND, "Referenced club is not synchronized or does not exist");
        }
        return buildResponse(DATA_INTEGRITY_ERROR, DATA_INTEGRITY_ERROR.getDescription());
    }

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

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ExceptionResponse> handleUnexpected(Exception exception) {
        log.error("Unhandled debate service exception", exception);
        return buildResponse(INTERNAL_ERROR, INTERNAL_ERROR.getDescription());
    }

    private boolean isClubForeignKeyViolation(DataIntegrityViolationException exception) {
        Throwable cause = exception;
        while (cause != null) {
            String message = cause.getMessage();
            if (message != null && message.contains("debates_club_id_fkey")) {
                return true;
            }
            cause = cause.getCause();
        }
        return false;
    }

    private ResponseEntity<ExceptionResponse> validationResponse(Set<String> errors) {
        return ResponseEntity.status(VALIDATION_ERROR.getHttpStatus()).body(
                ExceptionResponse.builder()
                        .timestamp(java.time.Instant.now())
                        .businessErrorCode(VALIDATION_ERROR.getCode())
                        .businessErrorDescription(VALIDATION_ERROR.getDescription())
                        .error(VALIDATION_ERROR.getDescription())
                        .validationErrors(errors)
                        .build()
        );
    }

    private ResponseEntity<ExceptionResponse> buildResponse(
            BusinessErrorCodes errorCode, String message) {
        return ResponseEntity.status(errorCode.getHttpStatus()).body(
                ExceptionResponse.builder()
                        .timestamp(java.time.Instant.now())
                        .businessErrorCode(errorCode.getCode())
                        .businessErrorDescription(errorCode.getDescription())
                        .error(message)
                        .build()
        );
    }
}
