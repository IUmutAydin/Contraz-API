package com.founder.fileservice.kafka.inbound.moderation;

public record ClubBannerRemovalRequestedEvent(
        Integer actionId,
        Integer reportId,
        Integer clubId
) {
}
