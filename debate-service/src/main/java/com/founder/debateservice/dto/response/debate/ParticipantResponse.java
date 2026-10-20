package com.founder.debateservice.dto.response.debate;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record ParticipantResponse(
    @Schema(description = "Unique participant record identifier", example = "1") Integer id,
    @Schema(description = "User information") UserInfo user,
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Schema(description = "Side before a participant side change", example = "OBSERVER") String previousSide,
    @Schema(description = "Side the participant is on", example = "FOR") String side,
    @Schema(description = "Role of the participant in the debate", example = "CREATOR") String role,
    @Schema(description = "Acceptance status of the participant", example = "ACCEPTED") String status
) {
    public ParticipantResponse(Integer id, UserInfo user, String side, String role, String status) {
        this(id, user, null, side, role, status);
    }

    @Builder
    public record UserInfo(
        @Schema(description = "User ID", example = "5") Integer userId,
        @Schema(description = "First name of the user", example = "Jane") String firstName,
        @Schema(description = "Last name of the user", example = "Smith") String lastName,
        @Schema(description = "Username of the user", example = "jane_smith") String userName,
        @Schema(description = "Profile picture URL", example = "https://media.contraz.app/3/abc.jpg") String profilePictureId
    ) {}
}
