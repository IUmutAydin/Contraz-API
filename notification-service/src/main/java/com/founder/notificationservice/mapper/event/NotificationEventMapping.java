package com.founder.notificationservice.mapper.event;

import com.founder.notificationservice.entity.outbox.EventType;

import java.time.Instant;

public record NotificationEventMapping(
        EventType type,
        Integer notificationId,
        Instant timestamp,
        Object event
) {
}
