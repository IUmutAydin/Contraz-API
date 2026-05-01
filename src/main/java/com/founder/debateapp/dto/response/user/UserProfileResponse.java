package com.founder.debateapp.dto.response.user;

public record UserProfileResponse(
        Integer id,
        Integer userId,
        String bio,
        String education,
        String profilePictureUrl,
        String location
) {}
