package com.founder.fileservice.dto.response;

import lombok.Builder;

@Builder
public record ParticipantResponse(
        Integer id,
        UserInfo user,
        String side,
        String role,
        String status
) {
    
    @Builder
    public record UserInfo(
            Integer userId,
            String firstName,
            String lastName,
            String userName,
            String profilePictureId
    ) {}
}
