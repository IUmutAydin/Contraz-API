package com.founder.debateapp.dto.response.debate;

import java.time.Instant;

public record ChatMessageResponse(
    String messageId,
    UserInfo user,
    String content,
    String replyTo,
    Instant createdAt,
    Instant editedAt,
    boolean deleted
) {
    public record UserInfo(
        Integer userId,
        String firstName,
        String lastName,
        String userName,
        String profilePictureId
    ) {}
}
