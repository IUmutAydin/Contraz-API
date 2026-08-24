package com.founder.notificationservice.kafka.inbound;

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
        List<Integer> recipientUserIds
) {
}
