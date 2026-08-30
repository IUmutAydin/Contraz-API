package com.founder.notificationservice.kafka.inbound.debate;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record DebateCancelledEvent(
        Integer debateId,
        String status,
        String title,
        String format,
        String visibility,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        List<Integer> recipientUserIds
) {}
