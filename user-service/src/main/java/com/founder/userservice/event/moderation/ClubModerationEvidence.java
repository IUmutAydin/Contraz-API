package com.founder.userservice.event.moderation;

import com.founder.userservice.entity.club.ClubVisibility;

public record ClubModerationEvidence(
        Integer clubId,
        String title,
        String description,
        String rules,
        String bannerRef,
        ClubVisibility visibility,
        Integer creatorUserId
) {
}
