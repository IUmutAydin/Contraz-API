package com.founder.debateapp.event;

public record ChatMessageDeletedEvent(
        Integer debateId,
        String messageId,
        Integer userId
) {}
