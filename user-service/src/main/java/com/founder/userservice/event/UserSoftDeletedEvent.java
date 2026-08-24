package com.founder.userservice.event;

public record UserSoftDeletedEvent(
        Integer userId
) {}
