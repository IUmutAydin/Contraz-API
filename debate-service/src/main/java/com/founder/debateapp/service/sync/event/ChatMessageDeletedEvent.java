package com.founder.debateapp.service.sync.event;

public record ChatMessageDeletedEvent(
        Integer debateId,
        String messageId,
        Integer userId
) {}
