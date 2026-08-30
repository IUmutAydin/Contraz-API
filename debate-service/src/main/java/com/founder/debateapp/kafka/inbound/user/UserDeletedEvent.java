package com.founder.debateapp.kafka.inbound.user;

public record UserDeletedEvent(
        Integer userId
) {}