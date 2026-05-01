package com.founder.debateapp.service.sync.event;

public record ProfileUpdatedEvent(
        Integer userId,
        String bio,
        String education,
        String profilePictureUrl,
        String location
) {}
