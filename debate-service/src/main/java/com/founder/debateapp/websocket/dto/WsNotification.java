package com.founder.debateapp.websocket.dto;

import lombok.Builder;

@Builder
public record WsNotification(
        Integer participantId,
        Integer userId,
        String firstName,
        String lastName,
        String userName,
        String side,
        String role,
        String status
) {}
