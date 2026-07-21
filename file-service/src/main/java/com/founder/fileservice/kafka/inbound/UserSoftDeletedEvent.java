package com.founder.fileservice.kafka.inbound;

public record UserSoftDeletedEvent(
        Integer userId
) {}