package com.founder.debateservice.event.participant;

public record ParticipantLeftEvent(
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
