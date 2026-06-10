package com.founder.fileservice.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ProfilePictureUploadRequest(
        @NotBlank @Schema(description = "Original file name including extension", example = "profile-photo.jpg") String fileName,
        @NotBlank @Schema(description = "MIME type of the image", example = "image/jpeg") String contentType,
        @NotNull @Positive @Schema(description = "File size in bytes", example = "524288") Long sizeBytes
) {}
