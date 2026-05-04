package com.founder.debateapp.dto.response.debate;

import lombok.Builder;

@Builder
public record LiveParticipantResponse(
        Integer userId,
        String firstName,
        String lastName,
        String userName,
        String avatarUrl,
        String side,
        String role,
        String status
) {}