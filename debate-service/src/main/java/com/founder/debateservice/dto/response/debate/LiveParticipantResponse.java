package com.founder.debateservice.dto.response.debate;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record LiveParticipantResponse(
    @Schema(description = "User ID of the participant", example = "5") Integer userId,
    @Schema(description = "First name of the participant", example = "Jane") String firstName,
    @Schema(description = "Last name of the participant", example = "Smith") String lastName,
    @Schema(description = "Username of the participant", example = "jane_smith") String userName,
    @Schema(description = "Side the participant is on", example = "FOR") String side,
    @Schema(description = "Role of the participant", example = "MODERATOR") String role,
    @Schema(description = "Acceptance status", example = "ACCEPTED") String status
) {}
