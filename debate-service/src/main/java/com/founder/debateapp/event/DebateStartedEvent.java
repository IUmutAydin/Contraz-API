package com.founder.debateapp.event;

import java.time.Instant;
import java.util.List;

public record DebateStartedEvent(
        Integer debateId,
        String title,
        String format,
        String visibility,
        List<String> tags,
        Integer creatorId,
        Instant createdAt,
        String status,
        Instant startedAt,
        List<Integer> recipientUserIds
) {}
