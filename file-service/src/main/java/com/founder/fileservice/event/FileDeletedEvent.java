package com.founder.fileservice.event;

import lombok.Builder;

@Builder
public record FileDeletedEvent(
        Integer fileId,
        Integer debateId,
        Integer userId,
        String objectKey
) {}
