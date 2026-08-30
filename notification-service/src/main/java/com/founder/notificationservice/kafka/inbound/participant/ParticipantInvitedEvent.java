package com.founder.notificationservice.kafka.inbound.participant;

public record ParticipantInvitedEvent(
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
