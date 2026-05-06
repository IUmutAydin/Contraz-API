package com.founder.debateapp.service.sync.event;

public record DebateCancelledEvent(
        Integer debateId,
        String status
) {}
