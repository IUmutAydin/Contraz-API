package com.founder.debateapp.service.sync.event;

public record ParticipantSideChangedEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String side
) {}
