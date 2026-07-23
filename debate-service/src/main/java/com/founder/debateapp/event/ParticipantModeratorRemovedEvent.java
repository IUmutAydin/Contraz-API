package com.founder.debateapp.event;

public record ParticipantModeratorRemovedEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String firstName,
        String lastName,
        String userName,
        String profilePictureId,
        String role
) {
    public ParticipantModeratorRemovedEvent(
            Integer participantId, Integer debateId, Integer userId,
            String firstName, String lastName, String userName, String role) {
        this(participantId, debateId, userId, firstName, lastName, userName, null, role);
    }
}
