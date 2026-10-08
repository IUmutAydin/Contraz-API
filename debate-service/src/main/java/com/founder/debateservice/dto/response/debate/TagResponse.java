package com.founder.debateservice.dto.response.debate;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record TagResponse(
    @Schema(description = "Tag name", example = "Technology") String name,
    @Schema(description = "Number of debates using this tag", example = "42") long debateCount
) {}
