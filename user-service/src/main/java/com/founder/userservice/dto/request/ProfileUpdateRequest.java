package com.founder.userservice.dto.request;

import jakarta.validation.constraints.Size;

public record ProfileUpdateRequest(
        @Size(max = 500, message = "Bio must be at most 500 characters")
        String bio,
        @Size(max = 255, message = "Education must be at most 255 characters")
        String education,
        @Size(max = 500, message = "Profile picture ID must be at most 500 characters")
        String profilePictureId,
        @Size(max = 255, message = "Location must be at most 255 characters")
        String location
) {}
