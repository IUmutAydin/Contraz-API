package com.founder.userservice.event.club;

import com.founder.userservice.entity.club.ClubVisibility;

public record ClubCreatedEvent(
        Integer clubId,
        String title,
        String description,
        String rules,
        String bannerRef,
        ClubVisibility visibility,
        Integer creatorUserId,
        boolean deleted
) {}
