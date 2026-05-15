package com.founder.debateapp.event;

import java.time.Instant;

public record DebateStartedEvent(
        Integer debateId,
        String status,
        Instant startedAt
) {}
