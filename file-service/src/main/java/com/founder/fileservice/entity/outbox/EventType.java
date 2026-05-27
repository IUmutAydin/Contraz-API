package com.founder.fileservice.entity.outbox;

import com.founder.fileservice.event.FileDeletedEvent;
import com.founder.fileservice.event.FileUploadedEvent;
import lombok.Getter;

@Getter
public enum EventType {
    FILE_UPLOADED(FileUploadedEvent.class),
    FILE_DELETED(FileDeletedEvent.class);

    private final Class<?> eventClass;

    EventType(Class<?> eventClass) {
        this.eventClass = eventClass;
    }
}
