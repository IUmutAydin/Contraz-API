package com.founder.debateapp.dto.response.debate;

import java.time.Instant;

public record ReactionResponse(
    String argumentId,
    UserInfo user,
    String type,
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
