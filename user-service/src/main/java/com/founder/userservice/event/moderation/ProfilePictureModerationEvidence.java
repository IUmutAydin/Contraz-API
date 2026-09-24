package com.founder.userservice.event.moderation;

public record ProfilePictureModerationEvidence(
        Integer userId,
        String profilePictureId
) {
}
