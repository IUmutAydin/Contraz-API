package com.founder.debateservice.event.participant;

public record ParticipantUnkickedEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String status
) {}
