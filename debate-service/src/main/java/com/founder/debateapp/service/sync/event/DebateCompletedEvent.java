package com.founder.debateapp.service.sync.event;

import java.time.Instant;

public record DebateCompletedEvent(
        Integer debateId,
        String status,
        Instant endedAt
) {}
