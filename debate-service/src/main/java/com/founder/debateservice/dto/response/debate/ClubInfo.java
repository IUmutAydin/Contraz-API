package com.founder.debateservice.dto.response.debate;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Schema(description = "Minimal club snapshot included in debate responses")
@Builder
public record ClubInfo(
        @Schema(description = "Club identifier", example = "7")
        Integer clubId,
        @Schema(description = "Club title snapshot", example = "Technology Club")
        String title,
        @Schema(description = "Club banner reference snapshot", example = "https://media.contraz.app/clubs/7/banner?v=2026-08-31T10%3A30%3A00Z")
        String bannerRef
) {}
