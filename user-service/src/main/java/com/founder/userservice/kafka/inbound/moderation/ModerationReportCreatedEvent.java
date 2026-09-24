package com.founder.userservice.kafka.inbound.moderation;

import com.founder.userservice.entity.moderation.ModerationTargetType;

import java.time.Instant;
import java.util.UUID;

public record ModerationReportCreatedEvent(
        UUID requestId,
        Integer reporterUserId,
        ModerationTargetType category,
        String targetId,
        Integer targetUserId,
        String reasonCode,
        String description,
        String evidence,
        Instant occurredAt
) {
}
