package com.founder.debateservice.websocket.dto;

import com.founder.debateservice.dto.response.debate.ParticipantResponse.UserInfo;
import lombok.Builder;

@Builder
public record WsParticipantSideChangedPayload(
        Integer id,
        UserInfo user,
        String previousSide,
        String side,
        String role,
        String status
) {}
