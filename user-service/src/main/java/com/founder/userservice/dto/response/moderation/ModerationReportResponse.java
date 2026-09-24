package com.founder.userservice.dto.response.moderation;

import com.fasterxml.jackson.databind.JsonNode;
import com.founder.userservice.entity.moderation.ModerationReportStatus;
import com.founder.userservice.entity.moderation.ModerationTargetType;
import lombok.Builder;

import java.time.Instant;

@Builder
public record ModerationReportResponse(
        Integer id,
        Integer reporterUserId,
        ModerationTargetType targetType,
        String targetId,
        Integer targetUserId,
        String reasonCode,
        String description,
        JsonNode evidence,
        ModerationReportStatus status,
        Instant createdAt,
        Instant updatedAt
) {
}
