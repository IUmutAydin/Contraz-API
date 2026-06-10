package com.founder.fileservice.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.Instant;

@Builder
public record ProfilePictureResponse(
        @Schema(description = "Unique profile picture metadata identifier", example = "1") Integer id,
        @Schema(description = "ID of the user who owns this profile picture", example = "3") Integer userId,
        @Schema(description = "Original file name including extension", example = "profile-photo.jpg") String originalName,
        @Schema(description = "MIME type of the image", example = "image/jpeg") String contentType,
        @Schema(description = "File size in bytes", example = "524288") Long sizeBytes,
        @Schema(description = "Current lifecycle status of the file", example = "COMPLETED") String status,
        @Schema(description = "Presigned S3 URL for downloading the image", example = "https://storage.example.com/profile-pictures/3/a1b2c3d4.jpg?X-Amz-Signature=...") String downloadUrl,
        @Schema(description = "Presigned S3 URL for uploading the image (only for PENDING status)", example = "https://storage.example.com/profile-pictures/3/a1b2c3d4.jpg?X-Amz-Signature=...") String uploadUrl,
        @Schema(description = "Timestamp when the profile picture record was created", example = "2026-06-15T10:30:00Z") Instant createdAt
) {}
