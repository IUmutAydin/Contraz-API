package com.founder.debateapp.service.sync.event;

import java.time.Instant;
import java.util.List;

public record DebateUpdatedEvent(
        Integer debateId,
        String title,
        String slug,
        String description,
        String topic,
        String status,
        String format,
        String visibility,
        String language,
        Integer maxParticipants,
        Integer minUpvotesToWin,
        Instant scheduledAt,
        Integer durationMinutes,
        String coverImageUrl,
        String rules,
        List<String> tags,
        boolean deleted
) {}
