package com.founder.debateservice.dto.request.debate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;

@Schema(description = "Request to open voting with an optional duration in seconds")
public record OpenVoteRequest(
    @Min(1)
    @Schema(description = "Vote duration in seconds (optional — null means no countdown)", example = "60", nullable = true)
    Integer durationSeconds
) {}
