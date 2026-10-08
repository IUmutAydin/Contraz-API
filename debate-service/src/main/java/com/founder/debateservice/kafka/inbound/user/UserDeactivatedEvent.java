package com.founder.debateservice.kafka.inbound.user;

public record UserDeactivatedEvent(
        Integer userId
) {}
