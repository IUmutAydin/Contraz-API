package com.founder.fileservice.exception.handler;

import lombok.Builder;

import java.time.Instant;

@Builder
public record ExceptionResponse(
        Instant timestamp,
        int status,
        String error,
        String code,
        String message,
        String path
) {}
