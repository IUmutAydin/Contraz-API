package com.founder.userservice.event.club;

import com.founder.userservice.entity.club.ClubMembershipRole;
import com.founder.userservice.entity.club.ClubMembershipStatus;

import java.util.List;

public record ClubMemberModeratorAssignedEvent(
        Integer membershipId,
        Integer clubId,
        Integer userId,
        String userFirstName,
        String userLastName,
        String userName,
        String profilePictureId,
        ClubMembershipRole role,
        ClubMembershipStatus status,
        String clubTitle,
        Integer actorUserId,
        List<Integer> recipientUserIds
) {}
