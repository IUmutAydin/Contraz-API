package com.founder.fileservice.dto.request.club;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ClubBannerUploadRequest(
        @NotBlank(message = "File name must not be blank")
        @Size(max = 255, message = "File name must be at most 255 characters")
        String fileName,
        @NotBlank(message = "Content type must not be blank")
        @Size(max = 127, message = "Content type must be at most 127 characters")
        String contentType,
        @Positive(message = "File size must be greater than 0")
        long sizeBytes
) {}
