package com.founder.userservice.dto.response.moderation;

import lombok.Builder;

import java.time.Instant;

@Builder
public record ModerationContentActionResponse(
        Integer id,
        Integer reportId,
        Integer targetUserId,
        String reasonCode,
        String note,
        Integer adminUserId,
        Integer updatedByAdminId,
        Instant createdAt,
        Instant updatedAt
) {
}
