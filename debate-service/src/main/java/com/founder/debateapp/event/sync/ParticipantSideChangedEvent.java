package com.founder.debateapp.event.sync;

public record ParticipantSideChangedEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String side
) {}
