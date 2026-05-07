package com.founder.debateapp.kafka.event;

public record UserCreatedEvent(
        Integer userId,
        String email,
        String firstName,
        String lastName,
        String userName
) {}
