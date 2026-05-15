package com.founder.debateapp.kafka.inbound;

public record UserSoftDeletedEvent(
        Integer userId
) {}