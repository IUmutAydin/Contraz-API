package com.founder.userservice.dto.response.profile;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.founder.userservice.dto.response.user.UserSearchResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import org.springframework.data.domain.Page;

@Builder
public record ProfileResponse(
        @Schema(description = "Owner user identifier", example = "1")
        Integer userId,
        @Schema(description = "Unique public username", example = "johndoe")
        String userName,
        @Schema(description = "User's first name", example = "John")
        String firstName,
        @Schema(description = "User's last name", example = "Doe")
        String lastName,
        @Schema(description = "User biography", example = "Full-stack developer passionate about microservices")
        String bio,
        @Schema(description = "Education information", example = "BSc Computer Science — MIT")
        String education,
        @Schema(description = "Profile picture URL (set automatically via file-service upload flow, read-only)", example = "42")
        String profilePictureId,
        @Schema(description = "Geographic location", example = "Istanbul, Turkey")
        String location,
        @Schema(description = "Paginated followers of the profile owner")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        Page<UserSearchResponse> followers,
        @Schema(description = "Paginated users followed by the profile owner")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        Page<UserSearchResponse> following,
        ProfileRelationshipResponse relationship
) {}
