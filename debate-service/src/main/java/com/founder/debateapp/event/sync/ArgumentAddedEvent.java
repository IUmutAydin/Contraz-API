package com.founder.debateapp.event.sync;

import java.time.Instant;

public record ArgumentAddedEvent(
        Integer debateId,
        String argumentId,
        Integer participantId,
        Integer userId,
        String side,
        String content,
        String mediaUrl,
        Instant createdAt
) {}
