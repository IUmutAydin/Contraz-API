package com.founder.userservice.kafka.event;

public record UserSoftDeletedEvent(
        Integer userId
) {}
