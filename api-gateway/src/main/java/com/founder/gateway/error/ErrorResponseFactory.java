package com.founder.gateway.error;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Component
public class ErrorResponseFactory {

    public ExceptionResponse body(
            GatewayErrorCodes errorCode, String path) {
        return body(errorCode, path, Map.of());
    }

    public ExceptionResponse body(
            GatewayErrorCodes errorCode,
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
