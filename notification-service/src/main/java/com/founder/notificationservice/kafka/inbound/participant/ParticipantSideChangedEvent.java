package com.founder.notificationservice.kafka.inbound.participant;

public record ParticipantSideChangedEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String side,
        String debateTitle
) {
}
