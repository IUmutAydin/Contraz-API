package com.founder.debateservice.dto.response.moderation;

import lombok.Builder;

import java.util.UUID;

@Builder
public record DebateModerationReportAcceptedResponse(UUID requestId) {
}
