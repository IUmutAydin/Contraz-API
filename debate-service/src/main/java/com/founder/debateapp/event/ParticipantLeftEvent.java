package com.founder.debateapp.event;

public record ParticipantLeftEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String status
) {}
