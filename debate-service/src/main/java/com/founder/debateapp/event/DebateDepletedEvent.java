package com.founder.debateapp.event;

import java.time.Instant;

public record DebateDepletedEvent(
        Integer debateId,
        String status,
        Instant endedAt
) {}
