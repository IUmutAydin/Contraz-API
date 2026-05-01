package com.founder.debateapp.dto.response.debate;

import java.time.Instant;

public record ChatMessageResponse(
    String messageId,
    Integer userId,
    String firstName,
    String lastName,
    String userName,
    String content,
    String replyTo,
    Instant createdAt,
    Instant editedAt,
    boolean deleted
) {}
