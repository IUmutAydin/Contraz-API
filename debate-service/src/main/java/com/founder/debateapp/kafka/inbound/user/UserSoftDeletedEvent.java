package com.founder.debateapp.kafka.inbound.user;

public record UserSoftDeletedEvent(
        Integer userId
) {}