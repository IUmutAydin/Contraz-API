package com.founder.userservice.event.profile;

public record ProfileUpdatedEvent(
        Integer userId,
        String bio,
        String education,
        String profilePictureId,
        String location
) {}
