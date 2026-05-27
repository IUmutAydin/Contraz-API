package com.founder.debateapp.kafka.inbound;

import lombok.Builder;

@Builder
public record FileUploadedEvent(
        Integer fileId,
        Integer debateId,
        Integer userId,
        String originalName,
        String objectKey,
        String contentType,
        Long sizeBytes
) {}
