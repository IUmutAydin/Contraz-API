package com.founder.debateservice.event.participant;

public record ParticipantLeftEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String side,
        String role,
        String status
) {}
