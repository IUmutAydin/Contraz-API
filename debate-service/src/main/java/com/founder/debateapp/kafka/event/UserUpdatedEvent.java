package com.founder.debateapp.kafka.event;

public record UserUpdatedEvent(
        Integer userId,
        String email,
        String firstName,
        String lastName,
        String userName
) {}
