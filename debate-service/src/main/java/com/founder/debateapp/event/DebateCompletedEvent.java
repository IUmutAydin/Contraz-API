package com.founder.debateapp.event;

import java.time.Instant;

public record DebateCompletedEvent(
        Integer debateId,
        String status,
        Instant endedAt
) {}
