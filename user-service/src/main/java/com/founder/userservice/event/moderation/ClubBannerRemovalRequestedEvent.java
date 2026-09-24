package com.founder.userservice.event.moderation;

import lombok.Builder;

@Builder
public record ClubBannerRemovalRequestedEvent(
        Integer actionId,
        Integer reportId,
        Integer clubId
) {
}
