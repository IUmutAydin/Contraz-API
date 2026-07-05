package com.founder.fileservice.entity.outbox;

import com.founder.fileservice.event.ProfilePictureUploadedEvent;

public enum EventType {

    PROFILE_PICTURE_UPLOADED(ProfilePictureUploadedEvent.class);

    private final Class<?> eventClass;

    EventType(Class<?> eventClass) {
        this.eventClass = eventClass;
    }

    public Class<?> getEventClass() {
        return eventClass;
    }
}
