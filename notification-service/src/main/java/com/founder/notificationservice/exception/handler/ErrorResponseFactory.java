package com.founder.notificationservice.exception.handler;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Component
public class ErrorResponseFactory {

    public ResponseEntity<ExceptionResponse> response(
            BusinessErrorCodes errorCode, String path) {
        return response(errorCode, path, Map.of());
    }

    public ResponseEntity<ExceptionResponse> response(
            BusinessErrorCodes errorCode,
            String path,
            Map<String, List<String>> validationErrors) {
        return ResponseEntity.status(errorCode.getHttpStatus()).body(
                body(errorCode, path, validationErrors));
    }

    public ExceptionResponse body(
            BusinessErrorCodes errorCode, String path) {
        return body(errorCode, path, Map.of());
    }

    public ExceptionResponse body(
            BusinessErrorCodes errorCode,
            String path,
            Map<String, List<String>> validationErrors) {
        return ExceptionResponse.builder()
                .timestamp(Instant.now())
                .status(errorCode.getHttpStatus().value())
                .code(errorCode.name())
                .businessErrorCode(errorCode.getCode())
                .message(errorCode.getMessage())
                .path(path)
                .validationErrors(validationErrors)
                .build();
    }
}
