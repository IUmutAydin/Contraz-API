package com.founder.debateapp.dto.request.debate;

import com.founder.debateapp.entity.debate.ParticipantSide;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record MicTeamRequest(
        @NotNull @Schema(description = "Side to grant mic (FOR or AGAINST)", example = "FOR")
        ParticipantSide side
) {}
