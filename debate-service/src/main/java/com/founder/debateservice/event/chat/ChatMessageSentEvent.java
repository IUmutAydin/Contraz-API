package com.founder.debateservice.event.chat;

import java.time.Instant;

public record ChatMessageSentEvent(
        Integer debateId,
        String messageId,
        Integer userId,
        String content,
        String replyTo,
        Instant createdAt
) {}
