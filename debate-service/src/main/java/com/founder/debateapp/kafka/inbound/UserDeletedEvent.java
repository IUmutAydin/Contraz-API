package com.founder.debateapp.kafka.inbound;

public record UserDeletedEvent(
        Integer userId
) {}