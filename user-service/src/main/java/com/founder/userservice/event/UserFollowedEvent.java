package com.founder.userservice.event;

import java.time.Instant;

public record UserFollowedEvent(
        Integer sourceUserId,
        Integer targetUserId,
        Instant occurredAt,
        String sourceFirstName,
        String sourceLastName,
        String sourceUserName,
        String sourceProfilePictureId
) {}
