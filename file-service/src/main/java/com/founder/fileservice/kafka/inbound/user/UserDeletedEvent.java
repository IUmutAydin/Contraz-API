package com.founder.fileservice.kafka.inbound.user;

public record UserDeletedEvent(
        Integer userId
) {}
