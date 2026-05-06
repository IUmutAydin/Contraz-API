package com.founder.debateapp.dto.response.debate;

import java.time.Instant;

public record ArgumentResponse(
    String argumentId,
    Integer participantId,
    Integer userId,
    String firstName,
    String lastName,
    String userName,
    String side,
    String content,
    String mediaUrl,
    Instant createdAt,
    Instant updatedAt
) {}
