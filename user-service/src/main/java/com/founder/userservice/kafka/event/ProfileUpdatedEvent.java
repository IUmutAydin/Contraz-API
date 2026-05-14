package com.founder.userservice.kafka.event;

public record ProfileUpdatedEvent(
        Integer userId,
        String bio,
        String education,
        String profilePictureId,
        String location
) {}
