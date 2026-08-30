package com.founder.fileservice.exception.handler;

import jakarta.servlet.http.HttpServletRequest;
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
import java.util.stream.Collectors;

import static com.founder.fileservice.exception.handler.BusinessErrorCodes.DATA_INTEGRITY_ERROR;
import static com.founder.fileservice.exception.handler.BusinessErrorCodes.INTERNAL_ERROR;
import static com.founder.fileservice.exception.handler.BusinessErrorCodes.VALIDATION_ERROR;

@Slf4j
@RestControllerAdvice
@Order
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ExceptionResponse> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception, HttpServletRequest request) {
        var message = exception.getBindingResult().getAllErrors().stream()
                .map(error -> error.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return buildResponse(VALIDATION_ERROR, message, request);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ExceptionResponse> handleMethodValidation(
            HandlerMethodValidationException exception, HttpServletRequest request) {
        var message = exception.getAllErrors().stream()
                .map(error -> error.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return buildResponse(VALIDATION_ERROR, message, request);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ExceptionResponse> handleConstraintViolation(
            ConstraintViolationException exception, HttpServletRequest request) {
        var message = exception.getConstraintViolations().stream()
                .map(violation -> violation.getPropertyPath() + ": " + violation.getMessage())
                .collect(Collectors.joining("; "));
        return buildResponse(VALIDATION_ERROR, message, request);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ExceptionResponse> handleTypeMismatch(
            MethodArgumentTypeMismatchException exception, HttpServletRequest request) {
        return buildResponse(VALIDATION_ERROR,
                "Invalid value for parameter: " + exception.getName(), request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ExceptionResponse> handleUnreadableMessage(
            HttpMessageNotReadableException exception, HttpServletRequest request) {
        return buildResponse(VALIDATION_ERROR, "Request body is invalid", request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ExceptionResponse> handleDataIntegrity(
            DataIntegrityViolationException exception, HttpServletRequest request) {
        return buildResponse(DATA_INTEGRITY_ERROR, DATA_INTEGRITY_ERROR.getDescription(), request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ExceptionResponse> handleUnexpected(
            Exception exception, HttpServletRequest request) {
        log.error("Unhandled file service exception: path={}", request.getRequestURI(), exception);
        return buildResponse(INTERNAL_ERROR, INTERNAL_ERROR.getDescription(), request);
    }

    private ResponseEntity<ExceptionResponse> buildResponse(
            BusinessErrorCodes errorCode, String message, HttpServletRequest request) {
        return ResponseEntity.status(errorCode.getHttpStatus()).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .status(errorCode.getHttpStatus().value())
                        .error(errorCode.getHttpStatus().getReasonPhrase())
                        .code(String.valueOf(errorCode.getCode()))
                        .message(message)
                        .path(request.getRequestURI())
                        .build()
        );
    }
}
