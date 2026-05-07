package com.founder.debateapp.service.sync.event;

import java.time.Instant;

public record ReactionAddedEvent(
        Integer debateId,
        String argumentId,
        Integer userId,
        String type,
        Instant createdAt
) {}
