package com.founder.debateapp.event.sync;

public record ParticipantLeftEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String status
) {}
