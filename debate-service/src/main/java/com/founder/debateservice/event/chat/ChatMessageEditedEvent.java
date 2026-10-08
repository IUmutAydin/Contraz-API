package com.founder.debateservice.event.chat;

import java.time.Instant;

public record ChatMessageEditedEvent(
        Integer debateId,
        String messageId,
        Integer userId,
        String content,
        Instant editedAt
) {}
