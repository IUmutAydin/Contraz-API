package com.founder.debateservice.event.debate;

import java.util.List;

public record DebateCancelledEvent(
        Integer debateId,
        String status,
        String title,
        String format,
        String visibility,
        List<Integer> recipientUserIds
) {}
