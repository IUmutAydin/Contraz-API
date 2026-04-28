package com.founder.debateapp.service.sync.event;

public record UserUpdatedEvent(
        Integer userId,
        String firstName,
        String lastName,
        String userName,
        String email
) {}
