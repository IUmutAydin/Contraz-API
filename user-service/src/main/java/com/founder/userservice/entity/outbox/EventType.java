package com.founder.userservice.entity.outbox;

import com.founder.userservice.kafka.event.*;

public enum EventType {

    USER_CREATED(UserCreatedEvent.class),
    USER_UPDATED(UserUpdatedEvent.class),
    PROFILE_UPDATED(ProfileUpdatedEvent.class),
    USER_SOFT_DELETED(UserSoftDeletedEvent.class),
    USER_DELETED(UserDeletedEvent.class);

    private final Class<?> eventClass;

    EventType(Class<?> eventClass) {
        this.eventClass = eventClass;
    }

    public Class<?> getEventClass() {
        return eventClass;
    }
}
