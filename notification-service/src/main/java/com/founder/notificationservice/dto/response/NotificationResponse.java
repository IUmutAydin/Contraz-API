package com.founder.notificationservice.dto.response;

import lombok.Builder;

import java.time.Instant;

@Builder
public record NotificationResponse(
        String event,
        Instant timestamp,
        Object data
) {
}
