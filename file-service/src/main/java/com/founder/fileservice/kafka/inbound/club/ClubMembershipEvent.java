package com.founder.fileservice.kafka.inbound.club;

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
        java.util.List<Integer> recipientUserIds
) {}
