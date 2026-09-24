package com.founder.userservice.event.moderation;

public record ClubBannerModerationEvidence(
        Integer clubId,
        String bannerRef,
        Integer creatorUserId
) {
}
