package com.founder.fileservice.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.Instant;

@Builder
public record DebateFileResponse(
        @Schema(description = "Unique file metadata identifier", example = "1") Integer id,
        @Schema(description = "ID of the debate this file belongs to", example = "5") Integer debateId,
        @Schema(description = "ID of the user who uploaded the file", example = "3") Integer userId,
        @Schema(description = "Original file name including extension", example = "research-paper.pdf") String originalName,
        @Schema(description = "S3 object key for the stored file", example = "debates/5/files/a1b2c3d4-e5f6-7890.pdf") String objectKey,
        @Schema(description = "MIME type of the file", example = "application/pdf") String contentType,
        @Schema(description = "File size in bytes", example = "1048576") Long sizeBytes,
        @Schema(description = "Current lifecycle status of the file", example = "COMPLETED") String status,
        @Schema(description = "Presigned S3 URL for downloading the file", example = "https://storage.example.com/debate-files/debates/5/files/abc.pdf?X-Amz-Signature=...") String downloadUrl,
        @Schema(description = "Presigned S3 URL for uploading the file (only for PENDING status)", example = "https://storage.example.com/debate-files/debates/5/files/abc.pdf?X-Amz-Signature=...") String uploadUrl,
        @Schema(description = "Timestamp when the file record was created", example = "2026-06-15T10:30:00Z") Instant createdAt
) {}
