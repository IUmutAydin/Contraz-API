package com.founder.userservice.event.moderation;

import com.founder.userservice.entity.moderation.ModerationTargetType;
import lombok.Builder;

@Builder
public record DebateContentRemovalRequestedEvent(
        Integer actionId,
        Integer reportId,
        ModerationTargetType category,
        String targetId,
        Integer targetUserId
) {
}
