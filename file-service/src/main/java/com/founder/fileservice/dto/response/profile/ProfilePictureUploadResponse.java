package com.founder.fileservice.dto.response.profile;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record ProfilePictureUploadResponse(
        @Schema(description = "Unique profile picture metadata identifier (use for confirm)", example = "1") Integer id,
        @Schema(description = "Presigned S3 URL for uploading the image (valid for 5 minutes)", example = "https://storage.example.com/profile-pictures/3/a1b2c3d4.jpg?X-Amz-Signature=...") String uploadUrl
) {}
