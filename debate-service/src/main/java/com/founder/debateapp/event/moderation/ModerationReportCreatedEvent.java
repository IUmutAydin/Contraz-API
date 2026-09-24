package com.founder.debateapp.event.moderation;

import com.founder.debateapp.entity.moderation.ModerationTargetType;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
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
