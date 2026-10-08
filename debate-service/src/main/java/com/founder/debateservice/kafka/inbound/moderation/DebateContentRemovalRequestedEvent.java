package com.founder.debateservice.kafka.inbound.moderation;

import com.founder.debateservice.entity.moderation.ModerationTargetType;

public record DebateContentRemovalRequestedEvent(
        Integer actionId,
        Integer reportId,
        ModerationTargetType category,
        String targetId,
        Integer targetUserId
) {
}
