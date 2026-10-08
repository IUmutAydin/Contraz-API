package com.founder.debateservice.dto.request.debate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ParticipantInviteRequest(
    @NotNull @Positive @Schema(description = "ID of the user to invite to the debate", example = "5") Integer userId
) {}
