package com.founder.debateapp.kafka.inbound;

import java.time.Instant;
import java.util.UUID;

public record UserUnfollowedEvent(UUID eventId, Integer sourceUserId, Integer targetUserId, Instant occurredAt) {}
