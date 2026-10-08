package com.founder.debateservice.kafka.inbound.social;

import java.time.Instant;

public record UserUnfollowedEvent(
        Integer sourceUserId,
        Integer targetUserId,
        Instant occurredAt,
        String sourceFirstName,
        String sourceLastName,
        String sourceUserName,
        String sourceProfilePictureId
) {}
