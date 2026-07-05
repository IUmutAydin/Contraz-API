package com.founder.fileservice.event;

public record ProfilePictureUploadedEvent(
        Integer userId,
        String profilePictureUrl,
        String objectKey
) {}
