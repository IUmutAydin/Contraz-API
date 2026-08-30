package com.founder.debateapp.event.chat;

public record ChatMessageDeletedEvent(
        Integer debateId,
        String messageId,
        Integer userId
) {}
