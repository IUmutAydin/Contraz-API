package com.founder.debateapp.service.sync.event;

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
