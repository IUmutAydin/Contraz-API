package com.founder.debateapp.service.sync.event;

import java.time.Instant;

public record ChatMessageEditedEvent(
        Integer debateId,
        String messageId,
        Integer userId,
        String content,
        Instant editedAt
) {}
