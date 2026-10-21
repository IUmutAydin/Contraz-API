package com.founder.debateservice.event.participant;

public record ParticipantSideChangedEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String previousSide,
        String side,
        String role,
        String status,
        String debateTitle
) {}
