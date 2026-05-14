package com.founder.debateapp.dto.request.debate;

import jakarta.validation.constraints.NotNull;

public record ParticipantInviteRequest(
    @NotNull Integer userId
) {}
