package com.founder.debateapp.dto.response.debate;

import java.time.Instant;
import java.util.List;

public record DebateResponse(
        Integer id,
        String title,
        String slug,
        String description,
        String topic,
        Integer creatorId,
        String status,
        String format,
        String visibility,
        String language,
        Integer maxParticipants,
        Instant scheduledAt,
        Instant startedAt,
        Instant endedAt,
        Integer durationMinutes,
        List<String> tags,
        Instant createdAt
) {}
