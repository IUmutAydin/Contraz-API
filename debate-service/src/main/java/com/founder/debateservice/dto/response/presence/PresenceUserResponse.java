package com.founder.debateservice.dto.response.presence;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record PresenceUserResponse(
    @Schema(description = "User ID") Integer userId,
    @Schema(description = "First name") String firstName,
    @Schema(description = "Last name") String lastName,
    @Schema(description = "Username") String userName,
    @Schema(description = "Profile picture URL") String profilePictureId,
    @Schema(description = "Current debate ID, if any") Integer debateId,
    @Schema(description = "Current debate title, if any") String debateTitle
) {}
