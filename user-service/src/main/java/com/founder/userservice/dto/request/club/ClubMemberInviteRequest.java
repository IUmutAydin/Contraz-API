package com.founder.userservice.dto.request.club;

import jakarta.validation.constraints.NotNull;

public record ClubMemberInviteRequest(
        @NotNull(message = "User id is required")
        Integer userId
) {}
