package com.founder.userservice.kafka.event;

import java.time.Instant;
import java.util.UUID;

public record UserFollowedEvent(UUID eventId, Integer sourceUserId, Integer targetUserId, Instant occurredAt) {}
