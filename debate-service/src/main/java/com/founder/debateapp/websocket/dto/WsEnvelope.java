package com.founder.debateapp.websocket.dto;

import java.time.Instant;

public record WsEnvelope<T>(
        String event,
        Integer debateId,
        Instant timestamp,
        T data
) {}
