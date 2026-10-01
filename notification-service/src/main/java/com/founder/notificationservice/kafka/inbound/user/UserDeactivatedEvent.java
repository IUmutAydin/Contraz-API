package com.founder.notificationservice.kafka.inbound.user;

public record UserDeactivatedEvent(
        Integer userId
) {}
