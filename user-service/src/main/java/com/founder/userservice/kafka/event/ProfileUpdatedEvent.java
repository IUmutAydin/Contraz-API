package com.founder.userservice.kafka.event;

public record ProfileUpdatedEvent(
        Integer userId,
        String bio,
        String education,
        String profilePictureUrl,
        String location
) {}
