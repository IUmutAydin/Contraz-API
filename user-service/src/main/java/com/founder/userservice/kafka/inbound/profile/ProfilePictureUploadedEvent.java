package com.founder.userservice.kafka.inbound.profile;

public record ProfilePictureUploadedEvent(
        Integer userId,
        String profilePictureUrl,
        String objectKey
) {}
