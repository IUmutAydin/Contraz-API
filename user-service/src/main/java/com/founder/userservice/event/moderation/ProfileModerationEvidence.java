package com.founder.userservice.event.moderation;

public record ProfileModerationEvidence(
        Integer userId,
        String userName,
        String firstName,
        String lastName,
        String bio,
        String education,
        String location,
        String profilePictureId
) {
}
