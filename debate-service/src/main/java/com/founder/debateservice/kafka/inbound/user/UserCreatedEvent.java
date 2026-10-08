package com.founder.debateservice.kafka.inbound.user;

public record UserCreatedEvent(
        Integer userId,
        String email,
        String firstName,
        String lastName,
        String userName,
        boolean enabled
) {}