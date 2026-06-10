package com.founder.debateapp.dto.response.debate;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record VoteCountResponse(
    @Schema(description = "Number of votes for the FOR side", example = "14") long forVotes,
    @Schema(description = "Number of votes for the AGAINST side", example = "10") long againstVotes,
    @Schema(description = "Total number of votes cast", example = "24") long totalVotes,
    @Schema(description = "Current vote status indicator", example = "OPEN") String voteStatus
) {}
