package com.founder.notificationservice.kafka.inbound.club;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record ClubMemberModeratorAssignedEvent(
        Integer membershipId,
        Integer clubId,
        Integer userId,
        String userFirstName,
        String userLastName,
        String userName,
        String profilePictureId,
        String role,
        String status,
        String clubTitle,
        Integer actorUserId,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        List<Integer> recipientUserIds
) {
}
