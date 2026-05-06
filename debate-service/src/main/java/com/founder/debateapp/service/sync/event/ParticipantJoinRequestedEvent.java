package com.founder.debateapp.service.sync.event;

public record ParticipantJoinRequestedEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String firstName,
        String lastName,
        String userName,
        String side,
        String role,
        String status
) {}
