package com.founder.debateservice.kafka.inbound.club;

import java.util.List;

public record ClubMembershipEvent(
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
        List<Integer> recipientUserIds
) {}
