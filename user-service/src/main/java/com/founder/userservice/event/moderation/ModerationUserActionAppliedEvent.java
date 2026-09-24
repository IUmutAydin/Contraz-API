package com.founder.userservice.event.moderation;

import com.founder.userservice.entity.moderation.ModerationActionDecision;
import com.founder.userservice.entity.moderation.ModerationTargetType;
import lombok.Builder;

import java.time.Instant;

@Builder
public record ModerationUserActionAppliedEvent(
        Integer actionId,
        Integer reportId,
        ModerationActionDecision decision,
        ModerationTargetType category,
        String targetId,
        Integer targetUserId,
        Instant endsAt,
        Instant occurredAt
) {
}
