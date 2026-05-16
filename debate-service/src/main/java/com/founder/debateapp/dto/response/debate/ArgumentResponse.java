package com.founder.debateapp.dto.response.debate;

import lombok.Builder;

import java.time.Instant;
import java.util.Map;

@Builder
public record ArgumentResponse(
    String argumentId,
    Integer participantId,
    UserInfo user,
    String side,
    String content,
    String replyTo,
    Instant createdAt,
    Instant updatedAt,
    Map<String, Integer> reactionCounts
) {
    public record UserInfo(
        Integer userId,
        String firstName,
        String lastName,
        String userName,
        String profilePictureId
    ) {}
}
