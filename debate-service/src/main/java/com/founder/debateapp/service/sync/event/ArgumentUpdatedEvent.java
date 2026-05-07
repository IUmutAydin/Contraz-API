package com.founder.debateapp.service.sync.event;

import java.time.Instant;

public record ArgumentUpdatedEvent(
        Integer debateId,
        String argumentId,
        Integer userId,
        String content,
        String mediaUrl,
        Instant updatedAt
) {}
