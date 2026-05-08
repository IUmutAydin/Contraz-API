package com.founder.debateapp.event.sync;

public record DebateCancelledEvent(
        Integer debateId,
        String status
) {}
