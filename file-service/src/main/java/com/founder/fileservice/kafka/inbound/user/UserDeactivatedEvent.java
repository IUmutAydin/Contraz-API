package com.founder.fileservice.kafka.inbound.user;

public record UserDeactivatedEvent(
        Integer userId
) {}
