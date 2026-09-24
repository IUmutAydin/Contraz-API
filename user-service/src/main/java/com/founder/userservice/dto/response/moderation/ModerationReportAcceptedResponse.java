package com.founder.userservice.dto.response.moderation;

import lombok.Builder;

import java.util.UUID;

@Builder
public record ModerationReportAcceptedResponse(UUID requestId) {
}
