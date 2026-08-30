package com.founder.notificationservice.kafka.inbound.debate;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.util.List;

public record DebateCompletedEvent(
        Integer debateId,
        String status,
        Instant endedAt,
        String title,
        String format,
        String visibility,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        List<Integer> recipientUserIds
) {}
