package com.founder.debateapp.kafka.inbound.user;

public record UserDeactivatedEvent(
        Integer userId
) {}
