package com.founder.debateapp.event.sync;

import java.time.Instant;
import java.util.List;

public record DebateCreatedEvent(
        Integer debateId,
        String title,
        String description,
        Integer creatorId,
        String creatorFirstName,
        String creatorLastName,
        String creatorUserName,
        String status,
        String format,
        String visibility,
        String language,
        Integer maxParticipants,
        Instant scheduledAt,
        Integer durationMinutes,
        String rules,
        List<String> tags
) {}
