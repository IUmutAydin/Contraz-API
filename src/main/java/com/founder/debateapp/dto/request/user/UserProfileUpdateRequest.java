package com.founder.debateapp.dto.request.user;

import jakarta.validation.constraints.Size;

public record UserProfileUpdateRequest(
        @Size(max = 1000) String bio,
        @Size(max = 255) String education,
        String profilePictureUrl,
        @Size(max = 255) String location
) {}
