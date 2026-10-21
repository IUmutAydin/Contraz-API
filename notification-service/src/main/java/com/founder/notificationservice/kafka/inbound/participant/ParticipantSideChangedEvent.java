package com.founder.notificationservice.kafka.inbound.participant;

public record ParticipantSideChangedEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String firstName,
        String lastName,
        String userName,
        String profilePictureId,
        String previousSide,
        String side,
        String role,
        String status,
        String debateTitle
) {}
