package com.founder.gateway.exception.handler;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;

import java.time.Instant;

@Builder
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ExceptionResponse(
        Instant timestamp,
        Integer businessErrorCode,
        String businessErrorDescription,
        String error
) {
}
