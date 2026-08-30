package com.founder.debateapp.kafka.inbound.user;

public record UserUpdatedEvent(
        Integer userId,
        String email,
        String firstName,
        String lastName,
        String userName,
        boolean enabled
) {}