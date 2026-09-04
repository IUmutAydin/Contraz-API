package com.founder.notificationservice.exception.handler;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Builder
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ExceptionResponse(
        Instant timestamp,
        int status,
        String code,
        Integer businessErrorCode,
        String title,
        String message,
        String path,
        Map<String, List<String>> validationErrors
) {
}
