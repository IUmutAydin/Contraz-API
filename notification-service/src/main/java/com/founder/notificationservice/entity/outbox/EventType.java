package com.founder.notificationservice.entity.outbox;

import com.founder.notificationservice.event.NotificationCreatedEvent;

public enum EventType {
    NOTIFICATION_CREATED(NotificationCreatedEvent.class);

    private final Class<?> eventClass;

    EventType(Class<?> eventClass) {
        this.eventClass = eventClass;
    }

    public Class<?> getEventClass() {
        return eventClass;
    }
}
