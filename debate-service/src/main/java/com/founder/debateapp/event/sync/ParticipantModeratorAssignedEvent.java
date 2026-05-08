package com.founder.debateapp.event.sync;

public record ParticipantModeratorAssignedEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String firstName,
        String lastName,
        String userName,
        String role
) {}
