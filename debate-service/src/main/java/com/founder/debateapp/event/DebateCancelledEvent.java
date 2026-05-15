package com.founder.debateapp.event;

public record DebateCancelledEvent(
        Integer debateId,
        String status
) {}
