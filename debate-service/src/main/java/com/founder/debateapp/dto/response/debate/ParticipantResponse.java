package com.founder.debateapp.dto.response.debate;

public record ParticipantResponse(
    Integer id,
    UserInfo user,
    String side,
    String role,
    String status
) {
    public record UserInfo(
        Integer userId,
        String firstName,
        String lastName,
        String userName,
        String profilePictureId
    ) {}
}
