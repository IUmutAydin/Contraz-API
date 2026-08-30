package com.founder.fileservice.kafka.inbound.user;

public record UserSoftDeletedEvent(
        Integer userId
) {}