package com.founder.notificationservice.kafka.inbound;

public record ParticipantSideChangedEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String side,
        String debateTitle
) {
}
