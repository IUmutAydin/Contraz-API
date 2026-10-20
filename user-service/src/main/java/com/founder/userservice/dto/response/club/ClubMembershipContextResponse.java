package com.founder.userservice.dto.response.club;

import com.founder.userservice.entity.club.ClubMembershipRole;
import com.founder.userservice.entity.club.ClubMembershipStatus;
import lombok.Builder;

@Builder
public record ClubMembershipContextResponse(
        ClubMembershipRole role,
        ClubMembershipStatus status
) {}
