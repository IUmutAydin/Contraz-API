package com.founder.debateservice.event.debate;

import java.time.Instant;
import java.util.List;

public record DebateStartedEvent(
        Integer debateId,
        String title,
        String format,
        String visibility,
        List<String> tags,
        Integer creatorId,
        Instant createdAt,
        String status,
        Instant startedAt,
        List<Integer> recipientUserIds,
        Integer clubId,
        String clubTitle,
        String clubBannerRef,
        Integer maxParticipants,
        Integer maxDebaters
) {
    public DebateStartedEvent(Integer debateId, String title, String format, String visibility,
                              List<String> tags, Integer creatorId, Instant createdAt, String status,
                              Instant startedAt, List<Integer> recipientUserIds) {
        this(debateId, title, format, visibility, tags, creatorId, createdAt, status, startedAt,
                recipientUserIds, null, null, null, null, null);
    }
}
