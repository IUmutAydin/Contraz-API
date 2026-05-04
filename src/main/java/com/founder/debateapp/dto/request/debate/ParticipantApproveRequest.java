package com.founder.debateapp.dto.request.debate;

import com.founder.debateapp.entity.debate.ParticipantSide;
import jakarta.validation.constraints.NotNull;

public record ParticipantApproveRequest(
    @NotNull ParticipantSide side
) {}