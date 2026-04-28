package com.founder.debateapp.service.sync.event;

public record DebateStartedEvent(
        Integer debateId,
        String status
) {}
