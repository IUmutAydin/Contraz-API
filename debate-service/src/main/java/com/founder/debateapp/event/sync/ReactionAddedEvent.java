package com.founder.debateapp.event.sync;

import java.time.Instant;

public record ReactionAddedEvent(
        Integer debateId,
        String argumentId,
        Integer userId,
        String type,
        Instant createdAt
) {}
