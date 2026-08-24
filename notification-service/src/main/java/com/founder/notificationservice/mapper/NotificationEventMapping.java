package com.founder.notificationservice.mapper;

import com.founder.notificationservice.entity.outbox.EventType;

public record NotificationEventMapping(
        EventType type,
        Object event
) {
}
