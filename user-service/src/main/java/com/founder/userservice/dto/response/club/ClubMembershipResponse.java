package com.founder.userservice.dto.response.club;

import com.founder.userservice.entity.club.ClubMembershipRole;
import com.founder.userservice.entity.club.ClubMembershipStatus;
import lombok.Builder;

import java.time.Instant;

@Builder
public record ClubMembershipResponse(
        Integer membershipId,
        Integer clubId,
        Integer userId,
        String userName,
        String firstName,
        String lastName,
        String profilePictureId,
        ClubMembershipRole role,
        ClubMembershipStatus status,
        Instant createdAt
) {}
