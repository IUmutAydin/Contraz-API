package com.founder.debateapp.event;

public record ParticipantDeclinedEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String status
) {}
