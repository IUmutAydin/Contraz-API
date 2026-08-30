package com.founder.fileservice.entity.outbox;

import com.founder.fileservice.event.profile.ProfilePictureUploadedEvent;
import com.founder.fileservice.event.club.ClubBannerUploadedEvent;

public enum EventType {

    PROFILE_PICTURE_UPLOADED(ProfilePictureUploadedEvent.class),
    CLUB_BANNER_UPLOADED(ClubBannerUploadedEvent.class);

    private final Class<?> eventClass;

    EventType(Class<?> eventClass) {
        this.eventClass = eventClass;
    }

    public Class<?> getEventClass() {
        return eventClass;
    }
}
