package com.founder.debateapp.event;

public record ParticipantSideChangedEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String side,
        String debateTitle
) {}
