package com.founder.debateapp.event;

public record ParticipantModeratorAssignedEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String firstName,
        String lastName,
        String userName,
        String profilePictureId,
        String role,
        String debateTitle
) {}
