package com.founder.fileservice.dto.response;

import lombok.Builder;

import java.time.Instant;

@Builder
public record ProfilePictureResponse(
        Integer id,
        Integer userId,
        String originalName,
        String contentType,
        Long sizeBytes,
        String status,
        String downloadUrl,
        String uploadUrl,
        Instant createdAt
) {}
