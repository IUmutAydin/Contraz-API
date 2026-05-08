package com.founder.debateapp.event.sync;

import java.time.Instant;

public record ArgumentUpdatedEvent(
        Integer debateId,
        String argumentId,
        Integer userId,
        String content,
        String mediaUrl,
        Instant updatedAt
) {}
