package com.founder.debateapp.websocket.dto;

import java.time.Instant;

public record WsEnvelope(
        String event,
        Integer debateId,
        Instant timestamp,
        Object data
) {}
