package com.founder.debateservice.event.argument;

import java.time.Instant;

public record ArgumentUpdatedEvent(
        Integer debateId,
        String argumentId,
        Integer userId,
        String content,
        Instant updatedAt
) {}
