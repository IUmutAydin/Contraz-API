package com.founder.notificationservice.kafka.inbound.participant;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record ParticipantJoinRequestedEvent(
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
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        List<Integer> recipientUserIds,
        String debateTitle
) {
}
