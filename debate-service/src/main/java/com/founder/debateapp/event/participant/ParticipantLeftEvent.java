package com.founder.debateapp.event.participant;

public record ParticipantLeftEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String status
) {}
