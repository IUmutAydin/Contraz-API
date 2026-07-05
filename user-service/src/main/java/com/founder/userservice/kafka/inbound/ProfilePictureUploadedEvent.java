package com.founder.userservice.kafka.inbound;

public record ProfilePictureUploadedEvent(
        Integer userId,
        String profilePictureUrl,
        String objectKey
) {}
