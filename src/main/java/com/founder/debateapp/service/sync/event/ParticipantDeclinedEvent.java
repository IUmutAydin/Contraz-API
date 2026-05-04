package com.founder.debateapp.service.sync.event;

public record ParticipantDeclinedEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String status
) {}