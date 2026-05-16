package com.founder.userservice.dto.response;

import lombok.Builder;

@Builder
public record ProfileResponse(
        Integer userId,
        String bio,
        String education,
        String profilePictureId,
        String location
) {}
