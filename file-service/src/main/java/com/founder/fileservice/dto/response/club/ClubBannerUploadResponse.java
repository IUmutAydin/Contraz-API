package com.founder.fileservice.dto.response.club;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record ClubBannerUploadResponse(
        Integer id,
        String uploadUrl,
        @Schema(description = "Cache-Control header required on the S3 upload request", example = "public, max-age=31536000, immutable") String cacheControl
) {}
