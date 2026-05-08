package com.founder.debateapp.event.sync;

public record ParticipantDeclinedEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String status
) {}
