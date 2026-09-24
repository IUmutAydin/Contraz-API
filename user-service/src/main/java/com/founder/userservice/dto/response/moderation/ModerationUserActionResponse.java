package com.founder.userservice.dto.response.moderation;

import com.founder.userservice.entity.moderation.ModerationActionDecision;
import lombok.Builder;

import java.time.Instant;

@Builder
public record ModerationUserActionResponse(
        Integer id,
        Integer reportId,
        ModerationActionDecision decision,
        Integer targetUserId,
        Instant endsAt,
        String reasonCode,
        String note,
        Integer adminUserId,
        Integer updatedByAdminId,
        Instant createdAt,
        Instant updatedAt
) {
}
