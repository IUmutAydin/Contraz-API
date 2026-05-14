package com.founder.debateapp.event.sync;

import java.time.Instant;
import java.util.List;

public record DebateUpdatedEvent(
        Integer debateId,
        String title,
        String description,
        String status,
        String format,
        String visibility,
        String language,
        Integer maxParticipants,
        Instant scheduledAt,
        Integer durationMinutes,
        String rules,
        List<String> tags,
        boolean deleted
) {}
