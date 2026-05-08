package com.founder.debateapp.event.kafka;

public record UserSoftDeletedEvent(
        Integer userId
) {}