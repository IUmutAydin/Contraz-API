package com.founder.debateapp.exception.handler;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.founder.debateapp.exception.handler.BusinessErrorCodes.*;

@Slf4j
@RestControllerAdvice
@Order
@RequiredArgsConstructor
public class GlobalExceptionHandler {

    private final ErrorResponseFactory errorResponseFactory;

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ExceptionResponse> handleDataIntegrity(
            DataIntegrityViolationException exception, HttpServletRequest request) {
        if (isClubForeignKeyViolation(exception)) {
            return errorResponseFactory.response(
                    CLUB_NOT_FOUND,
                    "Referenced club is not synchronized or does not exist",
                    request.getRequestURI());
        }
        log.error("Data integrity violation: path={}", request.getRequestURI(), exception);
        return errorResponseFactory.response(
                DATA_INTEGRITY_ERROR, DATA_INTEGRITY_ERROR.getDescription(), request.getRequestURI());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ExceptionResponse> handleValidation(
            MethodArgumentNotValidException exception, HttpServletRequest request) {
        return errorResponseFactory.response(
                VALIDATION_ERROR,
                VALIDATION_ERROR.getDescription(),
                request.getRequestURI(),
                validationErrors(exception));
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ExceptionResponse> handleMethodValidation(
            HandlerMethodValidationException exception, HttpServletRequest request) {
        Map<String, List<String>> errors = new LinkedHashMap<>();
        exception.getAllErrors().forEach(error -> addError(errors, "_global", error.getDefaultMessage()));
        return errorResponseFactory.response(
                VALIDATION_ERROR,
                VALIDATION_ERROR.getDescription(),
                request.getRequestURI(),
                errors);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ExceptionResponse> handleConstraintViolation(
            ConstraintViolationException exception, HttpServletRequest request) {
        Map<String, List<String>> errors = new LinkedHashMap<>();
        exception.getConstraintViolations().forEach(violation ->
                addError(errors, violation.getPropertyPath().toString(), violation.getMessage()));
        return errorResponseFactory.response(
                VALIDATION_ERROR,
                VALIDATION_ERROR.getDescription(),
                request.getRequestURI(),
                errors);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ExceptionResponse> handleTypeMismatch(
            MethodArgumentTypeMismatchException exception, HttpServletRequest request) {
        return errorResponseFactory.response(
                INVALID_PARAMETER,
                "Parameter '" + exception.getName() + "' has an invalid value",
                request.getRequestURI());
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ExceptionResponse> handleMissingParameter(
            MissingServletRequestParameterException exception, HttpServletRequest request) {
        return errorResponseFactory.response(
                INVALID_PARAMETER,
                "Required parameter '" + exception.getParameterName() + "' is missing",
                request.getRequestURI());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ExceptionResponse> handleUnreadableBody(
            HttpMessageNotReadableException exception, HttpServletRequest request) {
        return errorResponseFactory.response(
                INVALID_REQUEST, "Request body is invalid", request.getRequestURI());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ExceptionResponse> handleIllegalArgument(
            IllegalArgumentException exception, HttpServletRequest request) {
        return errorResponseFactory.response(
                INVALID_REQUEST, INVALID_REQUEST.getDescription(), request.getRequestURI());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ExceptionResponse> handleUnexpected(
            Exception exception, HttpServletRequest request) {
        log.error("Unhandled exception: path={}", request.getRequestURI(), exception);
        return errorResponseFactory.response(
                INTERNAL_ERROR, INTERNAL_ERROR.getDescription(), request.getRequestURI());
    }

    private Map<String, List<String>> validationErrors(MethodArgumentNotValidException exception) {
        Map<String, List<String>> errors = new LinkedHashMap<>();
        exception.getBindingResult().getFieldErrors()
                .forEach(error -> addError(errors, error.getField(), error.getDefaultMessage()));
        exception.getBindingResult().getGlobalErrors()
                .forEach(error -> addError(errors, error.getObjectName(), error.getDefaultMessage()));
        return errors;
    }

    private void addError(Map<String, List<String>> errors, String field, String message) {
        errors.computeIfAbsent(field, ignored -> new ArrayList<>()).add(message);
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

}
