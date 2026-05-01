package com.founder.debateapp.dto.request.user;

public record UserProfilePatchRequest(
        String bio,
        String education,
        String profilePictureUrl,
        String location
) {}
