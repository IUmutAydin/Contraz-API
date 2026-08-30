package com.founder.userservice.event.user;

public record UserSoftDeletedEvent(
        Integer userId
) {}
