package com.founder.debateapp.service.sync.event;

import java.time.Instant;

public record DebateStartedEvent(
        Integer debateId,
        String status,
        Instant startedAt
) {}
