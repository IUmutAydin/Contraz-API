package com.founder.debateapp.dto.request.debate;

import com.founder.debateapp.entity.debate.ParticipantSide;

public record ParticipantJoinRequest(
    ParticipantSide side
) {}
