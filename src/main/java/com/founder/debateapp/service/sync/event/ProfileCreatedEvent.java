package com.founder.debateapp.service.sync.event;

public record ProfileCreatedEvent(
        Integer userId,
        String bio,
        String education,
        String profilePictureUrl,
        String location
) {}
