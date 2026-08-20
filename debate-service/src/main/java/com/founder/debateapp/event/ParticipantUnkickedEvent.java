package com.founder.debateapp.event;

public record ParticipantUnkickedEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String status
) {}
