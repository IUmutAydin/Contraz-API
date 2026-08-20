package com.founder.debateapp.kafka.inbound;

import java.time.Instant;
import java.util.UUID;

public record UserUnblockedEvent(UUID eventId, Integer sourceUserId, Integer targetUserId, Instant occurredAt) {}
