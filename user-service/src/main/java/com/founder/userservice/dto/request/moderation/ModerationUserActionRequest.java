package com.founder.userservice.dto.request.moderation;

import com.founder.userservice.entity.moderation.ModerationActionDecision;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ModerationUserActionRequest(
        @NotNull ModerationActionDecision decision,
        @Size(max = 32) String reasonCode,
        @Size(max = 1000) String note,
        Long durationMs
) {
}
