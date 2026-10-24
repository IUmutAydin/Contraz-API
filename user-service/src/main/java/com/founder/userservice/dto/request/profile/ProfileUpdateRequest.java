package com.founder.userservice.dto.request.profile;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

public record ProfileUpdateRequest(
        @Schema(description = "User biography", example = "Full-stack developer passionate about microservices", maxLength = 120, nullable = true)
        @Size(max = 120, message = "Bio must be at most 120 characters")
        String bio,
        @Schema(description = "Education information", example = "BSc Computer Science — MIT", maxLength = 80, nullable = true)
        @Size(max = 80, message = "Education must be at most 80 characters")
        String education,
        @Schema(description = "Geographic location", example = "Istanbul, Turkey", maxLength = 60, nullable = true)
        @Size(max = 60, message = "Location must be at most 60 characters")
        String location
) {}
