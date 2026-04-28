package com.founder.debateapp.service.sync.event;

public record DebateCreatedEvent(
        Integer debateId,
        String title,
        String slug,
        String topic,
        Integer creatorId,
        String status,
        String format,
        String visibility,
        String language,
        Integer maxParticipants
) {}
