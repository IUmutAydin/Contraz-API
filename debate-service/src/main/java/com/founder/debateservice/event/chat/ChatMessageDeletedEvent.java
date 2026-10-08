package com.founder.debateservice.event.chat;

public record ChatMessageDeletedEvent(
        Integer debateId,
        String messageId,
        Integer userId
) {}
