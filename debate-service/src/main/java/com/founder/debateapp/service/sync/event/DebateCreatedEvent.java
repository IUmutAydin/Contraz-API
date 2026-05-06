package com.founder.debateapp.service.sync.event;

import java.time.Instant;
import java.util.List;

public record DebateCreatedEvent(
        Integer debateId,
        String title,
        String slug,
        String description,
        String topic,
        Integer creatorId,
        String creatorFirstName,
        String creatorLastName,
        String creatorUserName,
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
        List<String> tags
) {}
