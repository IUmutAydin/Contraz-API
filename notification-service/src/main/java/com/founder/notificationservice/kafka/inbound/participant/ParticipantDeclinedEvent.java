package com.founder.notificationservice.kafka.inbound.participant;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record ParticipantDeclinedEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String side,
        String role,
        String status,
        String firstName,
        String lastName,
        String userName,
        String profilePictureId,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        List<Integer> recipientUserIds,
        String debateTitle
) {
}
