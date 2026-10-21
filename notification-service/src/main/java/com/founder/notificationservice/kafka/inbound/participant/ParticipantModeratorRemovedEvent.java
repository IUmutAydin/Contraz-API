package com.founder.notificationservice.kafka.inbound.participant;

public record ParticipantModeratorRemovedEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String firstName,
        String lastName,
        String userName,
        String profilePictureId,
        String side,
        String role,
        String status,
        String debateTitle
) {
}
