package com.founder.fileservice.dto.response;

import lombok.Builder;

import java.time.Instant;

@Builder
public record DebateFileResponse(
        Integer id,
        Integer debateId,
        Integer userId,
        String originalName,
        String objectKey,
        String contentType,
        Long sizeBytes,
        String status,
        String downloadUrl,
        String uploadUrl,
        Instant createdAt
) {}
