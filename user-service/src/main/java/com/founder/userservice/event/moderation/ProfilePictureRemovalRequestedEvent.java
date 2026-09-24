package com.founder.userservice.event.moderation;

import lombok.Builder;

@Builder
public record ProfilePictureRemovalRequestedEvent(
        Integer actionId,
        Integer reportId,
        Integer userId
) {
}
