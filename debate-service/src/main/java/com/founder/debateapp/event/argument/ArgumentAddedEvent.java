package com.founder.debateapp.event.argument;

import java.time.Instant;

public record ArgumentAddedEvent(
        Integer debateId,
        String argumentId,
        Integer participantId,
        Integer userId,
        String side,
        String content,
        Instant createdAt
) {}
