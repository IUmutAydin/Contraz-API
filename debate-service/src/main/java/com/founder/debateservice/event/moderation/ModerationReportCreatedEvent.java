package com.founder.debateservice.event.moderation;

import com.founder.debateservice.entity.moderation.ModerationTargetType;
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
