package com.founder.debateapp.kafka.inbound;

import lombok.Builder;

@Builder
public record FileDeletedEvent(
        Integer fileId,
        Integer debateId,
        Integer userId,
        String objectKey
) {}
