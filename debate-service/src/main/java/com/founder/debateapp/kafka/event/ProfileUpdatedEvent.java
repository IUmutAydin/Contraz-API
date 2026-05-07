package com.founder.debateapp.kafka.event;

public record ProfileUpdatedEvent(
        Integer userId,
        String bio,
        String education,
        String profilePictureUrl,
        String location
) {}
