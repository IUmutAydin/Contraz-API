package com.founder.userservice.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

public record ProfileUpdateRequest(
        @Schema(description = "User biography", example = "Full-stack developer passionate about microservices", maxLength = 100, nullable = true)
        @Size(max = 100, message = "Bio must be at most 100 characters")
        String bio,
        @Schema(description = "Education information", example = "BSc Computer Science — MIT", maxLength = 255, nullable = true)
        @Size(max = 255, message = "Education must be at most 255 characters")
        String education,
        @Schema(description = "Profile picture file identifier from file-service", example = "42", maxLength = 500, nullable = true)
        @Size(max = 500, message = "Profile picture ID must be at most 500 characters")
        String profilePictureId,
        @Schema(description = "Geographic location", example = "Istanbul, Turkey", maxLength = 255, nullable = true)
        @Size(max = 255, message = "Location must be at most 255 characters")
        String location
) {}
