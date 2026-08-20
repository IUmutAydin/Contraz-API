package com.founder.userservice.kafka.event;

import java.time.Instant;
import java.util.UUID;

public record UserBlockedEvent(UUID eventId, Integer sourceUserId, Integer targetUserId, Instant occurredAt) {}
