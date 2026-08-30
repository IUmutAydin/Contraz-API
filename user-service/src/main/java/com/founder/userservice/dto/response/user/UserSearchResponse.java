package com.founder.userservice.dto.response.user;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record UserSearchResponse(
        @Schema(description = "Unique user identifier", example = "42")
        Integer userId,
        @Schema(description = "Unique public username", example = "john_doe42")
        String userName,
        @Schema(description = "User's first name", example = "John")
        String firstName,
        @Schema(description = "User's last name", example = "Doe")
        String lastName,
        @Schema(description = "Profile picture URL", example = "https://cdn.example.com/profile/42.jpg")
        String profilePictureId
) {}
