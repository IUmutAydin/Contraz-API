package com.founder.debateservice.websocket.dto;

import lombok.Builder;

import java.time.Instant;
import java.util.List;

@Builder
public record WsSessionPayload(
        Integer debateId,
        String title,
        String status,
        String format,
        String visibility,
        List<String> tags,
        Instant startedAt,
        Instant endedAt
) {}
