package com.founder.debateapp.kafka.inbound.moderation;

import com.founder.debateapp.entity.moderation.ModerationTargetType;

public record DebateContentRemovalRequestedEvent(
        Integer actionId,
        Integer reportId,
        ModerationTargetType category,
        String targetId,
        Integer targetUserId
) {
}
