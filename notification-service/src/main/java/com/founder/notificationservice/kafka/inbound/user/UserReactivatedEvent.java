package com.founder.notificationservice.kafka.inbound.user;

public record UserReactivatedEvent(
        Integer userId,
        String email,
        String firstName,
        String lastName,
        String userName,
        boolean enabled,
        String bio,
        String education,
        String profilePictureId,
        String location
) {}
