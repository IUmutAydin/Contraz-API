package com.founder.fileservice.kafka.inbound;

public record UserDeletedEvent(
        Integer userId
) {}
