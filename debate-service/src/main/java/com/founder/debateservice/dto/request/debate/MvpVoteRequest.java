package com.founder.debateservice.dto.request.debate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record MvpVoteRequest(
        @NotNull @Positive
        @Schema(description = "Accepted FOR or AGAINST participant user ID receiving the vote", example = "42")
        Integer candidateId
) {}
