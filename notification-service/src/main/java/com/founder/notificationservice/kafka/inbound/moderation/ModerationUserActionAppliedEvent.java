package com.founder.notificationservice.kafka.inbound.moderation;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;

public record ModerationUserActionAppliedEvent(
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        Integer actionId,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        Integer reportId,
        String decision,
        String category,
        String targetId,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        Integer targetUserId,
        Instant endsAt,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        Instant occurredAt
) {
}
