package com.founder.userservice.event.club;

import com.founder.userservice.entity.club.ClubMembershipRole;
import com.founder.userservice.entity.club.ClubMembershipStatus;

public record ClubMemberUnkickedEvent(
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
        Integer actorUserId
) {}
