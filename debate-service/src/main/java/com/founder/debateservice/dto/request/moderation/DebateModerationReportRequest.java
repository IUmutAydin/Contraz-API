package com.founder.debateservice.dto.request.moderation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DebateModerationReportRequest(
        @NotBlank
        @Size(max = 32)
        String reasonCode,
        @Size(max = 1000)
        String description
) {
}
