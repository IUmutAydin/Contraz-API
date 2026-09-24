package com.founder.fileservice.kafka.inbound.moderation;

public record ProfilePictureRemovalRequestedEvent(
        Integer actionId,
        Integer reportId,
        Integer userId
) {
}
