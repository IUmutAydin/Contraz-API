package com.founder.debateapp.kafka.event;

public record UserSoftDeletedEvent(
        Integer userId
) {}
