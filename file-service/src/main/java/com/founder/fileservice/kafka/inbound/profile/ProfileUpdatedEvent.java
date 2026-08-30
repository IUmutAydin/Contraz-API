package com.founder.fileservice.kafka.inbound.profile;

public record ProfileUpdatedEvent(
        Integer userId,
        String bio,
        String education,
        String profilePictureId,
        String location
) {}