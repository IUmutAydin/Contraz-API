package com.founder.fileservice.event.profile;

public record ProfilePictureUploadedEvent(
        Integer userId,
        String profilePictureUrl,
        String objectKey
) {}
