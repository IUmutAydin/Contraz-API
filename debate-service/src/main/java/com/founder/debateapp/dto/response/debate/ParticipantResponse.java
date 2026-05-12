package com.founder.debateapp.dto.response.debate;

import java.time.Instant;

public record ParticipantResponse(
    Integer id,
    UserInfo user,
    String side,
    String role,
    String status,
    Instant createdAt
) {
    public record UserInfo(
        Integer userId,
        String firstName,
        String lastName,
        String userName,
        String profilePictureId
    ) {}
}
