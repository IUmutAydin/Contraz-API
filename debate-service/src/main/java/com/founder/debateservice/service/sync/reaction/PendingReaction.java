package com.founder.debateservice.service.sync.reaction;

import java.time.Instant;

public record PendingReaction(
        String operation,
        String argumentId,
        Integer userId,
        String type,
        Instant createdAt
) {}
