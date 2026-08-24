package com.founder.notificationservice.websocket.dto;

import java.time.Instant;

public record WsEnvelope<T>(
        String event,
        Instant timestamp,
        T data
) {
}
