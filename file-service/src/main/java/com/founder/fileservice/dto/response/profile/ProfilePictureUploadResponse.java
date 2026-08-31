package com.founder.fileservice.dto.response.profile;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record ProfilePictureUploadResponse(
        @Schema(description = "Unique profile picture metadata identifier (use for confirm)", example = "1") Integer id,
        @Schema(description = "Presigned S3 URL for uploading the image (valid for 5 minutes)", example = "https://storage.example.com/users/3/profile-picture?X-Amz-Signature=...") String uploadUrl,
        @Schema(description = "Cache-Control header required on the S3 upload request", example = "public, max-age=31536000, immutable") String cacheControl
) {}
