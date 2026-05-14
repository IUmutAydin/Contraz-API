package com.founder.userservice.kafka.event;

public record UserDeletedEvent(
        Integer userId
) {}
