package com.founder.debateservice.event.reaction;

import java.time.Instant;

public record ReactionAddedEvent(
        Integer debateId,
        String argumentId,
        Integer userId,
        String type,
        Instant createdAt
) {}
