package com.founder.userservice.dto.request.moderation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ModerationReportRequest(
        @NotBlank
        @Size(max = 32)
        String reasonCode,
        @Size(max = 1000)
        String description
) {
}
