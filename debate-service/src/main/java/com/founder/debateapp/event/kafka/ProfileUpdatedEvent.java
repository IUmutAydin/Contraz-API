package com.founder.debateapp.event.kafka;

public record ProfileUpdatedEvent(
        Integer userId,
        String bio,
        String education,
        String profilePictureUrl,
        String location
) {}