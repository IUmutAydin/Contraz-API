package com.founder.fileservice.dto.request.profile;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ProfilePictureUploadRequest(
        @NotBlank @Size(max = 255, message = "File name must be at most 255 characters") @Schema(description = "Original file name including extension", example = "profile-photo.jpg", maxLength = 255) String fileName,
        @NotBlank @Size(max = 127, message = "Content type must be at most 127 characters") @Pattern(regexp = "^[a-z]+/[a-z0-9.+\\-]+$", message = "Content type must be a valid MIME type") @Schema(description = "MIME type of the image", example = "image/jpeg", maxLength = 127) String contentType,
        @NotNull @Positive @Schema(description = "File size in bytes", example = "524288") Long sizeBytes
) {}
