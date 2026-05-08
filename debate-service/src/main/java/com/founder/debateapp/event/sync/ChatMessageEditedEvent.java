package com.founder.debateapp.event.sync;

import java.time.Instant;

public record ChatMessageEditedEvent(
        Integer debateId,
        String messageId,
        Integer userId,
        String content,
        Instant editedAt
) {}
