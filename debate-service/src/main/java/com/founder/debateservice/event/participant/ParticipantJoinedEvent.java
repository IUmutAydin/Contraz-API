package com.founder.debateservice.event.participant;

public record ParticipantJoinedEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String firstName,
        String lastName,
        String userName,
        String profilePictureId,
        String side,
        String role,
        String status
) {}
