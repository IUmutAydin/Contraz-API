package com.founder.notificationservice.exception.handler;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Component
public class ErrorResponseFactory {

    public ResponseEntity<ExceptionResponse> response(
            BusinessErrorCodes errorCode, String message, String path) {
        return response(errorCode, message, path, Map.of());
    }

    public ResponseEntity<ExceptionResponse> response(
            BusinessErrorCodes errorCode,
            String message,
            String path,
            Map<String, List<String>> validationErrors) {
        return ResponseEntity.status(errorCode.getHttpStatus()).body(
                body(errorCode, message, path, validationErrors));
    }

    public ExceptionResponse body(
            BusinessErrorCodes errorCode, String message, String path) {
        return body(errorCode, message, path, Map.of());
    }

    public ExceptionResponse body(
            BusinessErrorCodes errorCode,
            String message,
            String path,
            Map<String, List<String>> validationErrors) {
        return ExceptionResponse.builder()
                .timestamp(Instant.now())
                .status(errorCode.getHttpStatus().value())
                .code(errorCode.name())
                .businessErrorCode(errorCode.getCode())
                .title(errorCode.getDescription())
                .message(message)
                .path(path)
                .validationErrors(validationErrors)
                .build();
    }
}
