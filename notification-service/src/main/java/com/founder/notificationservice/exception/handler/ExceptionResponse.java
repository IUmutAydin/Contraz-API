package com.founder.notificationservice.exception.handler;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;

import java.time.Instant;
import java.util.Set;

@Builder
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ExceptionResponse(
        Instant timestamp,
        Integer businessErrorCode,
        String businessErrorDescription,
        String error,
        String description,
        Set<String> validationErrors
) {
}
