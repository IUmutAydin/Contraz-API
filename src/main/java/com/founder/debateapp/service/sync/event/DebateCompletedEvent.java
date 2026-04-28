package com.founder.debateapp.service.sync.event;

public record DebateCompletedEvent(
        Integer debateId,
        String status
) {}
