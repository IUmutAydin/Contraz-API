package com.founder.debateservice.event.debate;

import java.time.Instant;
import java.util.List;

public record DebateCreatedEvent(
        Integer debateId,
        String title,
        String description,
        Integer creatorId,
        Integer creatorParticipantId,
        String status,
        String format,
        String visibility,
        String language,
        Integer maxParticipants,
        Instant scheduledAt,
        Integer durationMinutes,
        String rules,
        List<String> tags,
        Integer clubId,
        String clubTitle,
        String clubBannerRef,
        Integer maxDebaters
) {
    public DebateCreatedEvent(Integer debateId, String title, String description, Integer creatorId,
                              Integer creatorParticipantId, String status, String format, String visibility,
                              String language, Integer maxParticipants, Instant scheduledAt,
                              Integer durationMinutes, String rules, List<String> tags) {
        this(debateId, title, description, creatorId, creatorParticipantId, status, format, visibility,
                language, maxParticipants, scheduledAt, durationMinutes, rules, tags,
                null, null, null, null);
    }
}
