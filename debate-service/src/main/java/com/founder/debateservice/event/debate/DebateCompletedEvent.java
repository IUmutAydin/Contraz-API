package com.founder.debateservice.event.debate;

import java.time.Instant;
import java.util.List;

public record DebateCompletedEvent(
        Integer debateId,
        String status,
        Instant endedAt,
        String title,
        String format,
        String visibility,
        List<Integer> recipientUserIds
) {}
