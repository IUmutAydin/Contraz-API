package com.founder.debateapp.event.sync;

public record ChatMessageDeletedEvent(
        Integer debateId,
        String messageId,
        Integer userId
) {}
