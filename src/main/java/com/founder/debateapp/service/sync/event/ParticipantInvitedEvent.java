package com.founder.debateapp.service.sync.event;

public record ParticipantInvitedEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String side,
        String role,
        String status
) {}
