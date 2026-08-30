package com.founder.notificationservice.kafka.inbound.debate;

import com.fasterxml.jackson.annotation.JsonProperty;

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
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        List<Integer> recipientUserIds,
        Integer clubId,
        String clubTitle,
        String clubBannerRef
) {
    public DebateStartedEvent(Integer debateId, String title, String format, String visibility,
                              List<String> tags, Integer creatorId, Instant createdAt, String status,
                              Instant startedAt, List<Integer> recipientUserIds) {
        this(debateId, title, format, visibility, tags, creatorId, createdAt, status, startedAt,
                recipientUserIds, null, null, null);
    }
}
