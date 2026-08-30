package com.founder.debateapp.event.participant;

public record ParticipantSideChangedEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String side,
        String debateTitle
) {}
