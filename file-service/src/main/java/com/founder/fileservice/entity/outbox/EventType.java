package com.founder.fileservice.entity.outbox;

import com.founder.fileservice.event.profile.ProfilePictureUploadedEvent;
import com.founder.fileservice.event.profile.ProfilePictureDeletedEvent;
import com.founder.fileservice.event.club.ClubBannerUploadedEvent;
import com.founder.fileservice.event.club.ClubBannerDeletedEvent;

public enum EventType {

    PROFILE_PICTURE_UPLOADED(ProfilePictureUploadedEvent.class),
    PROFILE_PICTURE_DELETED(ProfilePictureDeletedEvent.class),
    CLUB_BANNER_UPLOADED(ClubBannerUploadedEvent.class),
    CLUB_BANNER_DELETED(ClubBannerDeletedEvent.class);

    private final Class<?> eventClass;

    EventType(Class<?> eventClass) {
        this.eventClass = eventClass;
    }

    public Class<?> getEventClass() {
        return eventClass;
    }
}
