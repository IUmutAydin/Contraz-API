package com.founder.debateapp.service.sync.event;

public record DebateUpdatedEvent(
        Integer debateId,
        String title,
        String slug,
        String topic,
        String status,
        String format,
        String visibility
) {}
