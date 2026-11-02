package com.founder.debateservice.event.debate;

import java.time.Instant;
import java.util.List;

public record DebateUpdatedEvent(
        Integer debateId,
        String title,
        String description,
        Integer creatorId,
        Instant createdAt,
        String status,
        String format,
        String visibility,
        String language,
        Integer maxParticipants,
        Instant scheduledAt,
        Integer durationMinutes,
        String rules,
        List<String> tags,
        boolean deleted,
        Integer clubId,
        String clubTitle,
        String clubBannerRef,
        Integer maxDebaters
) {
    public DebateUpdatedEvent(Integer debateId, String title, String description, Integer creatorId,
                              Instant createdAt, String status, String format, String visibility,
                              String language, Integer maxParticipants, Instant scheduledAt,
                              Integer durationMinutes, String rules, List<String> tags, boolean deleted) {
        this(debateId, title, description, creatorId, createdAt, status, format, visibility, language,
                maxParticipants, scheduledAt, durationMinutes, rules, tags, deleted,
                null, null, null, null);
    }
}
