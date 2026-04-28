package com.founder.debateapp.service.sync.event;

public record ParticipantAcceptedEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String status
) {}
