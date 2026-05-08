package com.founder.debateapp.event.kafka;

public record UserDeletedEvent(
        Integer userId
) {}