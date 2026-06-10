package com.founder.debateapp.dto.request.debate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record ParticipantInviteRequest(
    @NotNull @Schema(description = "ID of the user to invite to the debate", example = "5") Integer userId
) {}
