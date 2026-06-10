package com.founder.debateapp.dto.request.debate;

import com.founder.debateapp.entity.debate.ParticipantSide;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record ChangeSideRequest(
        @NotNull @Schema(description = "The side to switch to", example = "FOR") ParticipantSide side
) {}
