package com.founder.debateapp.websocket.dto;

import lombok.Builder;

@Builder
public record WsNotification(
        Integer participantId,
        Integer userId,
        String firstName,
        String lastName,
        String userName,
        String profilePictureId,
        String side,
        String role,
        String status
) {
    public WsNotification(
            Integer participantId, Integer userId,
            String firstName, String lastName, String userName,
            String side, String role, String status) {
        this(participantId, userId, firstName, lastName, userName,
                null, side, role, status);
    }
}
