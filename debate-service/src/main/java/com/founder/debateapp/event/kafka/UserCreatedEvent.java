package com.founder.debateapp.event.kafka;

public record UserCreatedEvent(
        Integer userId,
        String email,
        String firstName,
        String lastName,
        String userName,
        boolean enabled
) {}