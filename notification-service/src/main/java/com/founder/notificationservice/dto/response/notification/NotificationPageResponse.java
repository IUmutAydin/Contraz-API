package com.founder.notificationservice.dto.response.notification;

import lombok.Builder;

import java.util.List;

@Builder
public record NotificationPageResponse(
        List<NotificationResponse> items,
        Integer nextCursor,
        boolean hasMore
) {
}
