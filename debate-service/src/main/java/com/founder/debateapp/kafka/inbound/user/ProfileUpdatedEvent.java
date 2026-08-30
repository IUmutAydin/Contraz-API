package com.founder.debateapp.kafka.inbound.user;

public record ProfileUpdatedEvent(
        Integer userId,
        String bio,
        String education,
        String profilePictureId,
        String location
) {}