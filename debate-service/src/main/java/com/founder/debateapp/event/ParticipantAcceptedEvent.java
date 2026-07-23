package com.founder.debateapp.event;

public record ParticipantAcceptedEvent(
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
) {
    public ParticipantAcceptedEvent(
            Integer participantId, Integer debateId, Integer userId,
            String firstName, String lastName, String userName,
            String side, String role, String status) {
        this(participantId, debateId, userId, firstName, lastName, userName,
                null, side, role, status);
    }
}
