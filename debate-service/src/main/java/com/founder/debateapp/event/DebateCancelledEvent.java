package com.founder.debateapp.event;

import java.util.List;

public record DebateCancelledEvent(
        Integer debateId,
        String status,
        String title,
        String format,
        String visibility,
        List<Integer> recipientUserIds
) {}
