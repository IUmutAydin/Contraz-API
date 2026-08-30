package com.founder.userservice.dto.request.club;

import com.founder.userservice.entity.club.ClubMembershipRole;
import jakarta.validation.constraints.NotNull;

public record ClubMemberInviteRequest(
        @NotNull(message = "User id is required")
        Integer userId,
        ClubMembershipRole role
) {}
