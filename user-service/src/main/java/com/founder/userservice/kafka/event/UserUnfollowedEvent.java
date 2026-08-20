package com.founder.userservice.kafka.event;

import java.time.Instant;
import java.util.UUID;

public record UserUnfollowedEvent(UUID eventId, Integer sourceUserId, Integer targetUserId, Instant occurredAt) {}
