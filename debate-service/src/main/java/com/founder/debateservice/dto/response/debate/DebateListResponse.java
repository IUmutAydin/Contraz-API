package com.founder.debateservice.dto.response.debate;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.With;

import java.time.Instant;
import java.util.List;


@Builder
@With
public record DebateListResponse(
    @Schema(description = "Unique debate identifier", example = "1") Integer debateId,
    @Schema(description = "Title of the debate", example = "Should AI Replace Human Teachers?") String title,
    @Schema(description = "Current status of the debate", example = "LIVE") String status,
    @Schema(description = "Debate format", example = "ONE_VS_ONE") String format,
    @Schema(description = "Visibility level", example = "PUBLIC") String visibility,
    @Schema(description = "Tags for categorizing the debate", example = "[\"education\",\"technology\"]") List<String> tags,
    @Schema(description = "Creator information") CreatorInfo creator,
    @Schema(description = "Timestamp when the debate was created", example = "2026-06-15T10:30:00Z") Instant createdAt,
    @Schema(description = "Number of participants currently in the debate", example = "7") Integer participantCount,
    @Schema(description = "Number of FOR and AGAINST accepted participants, excluding observers", example = "5") Integer sideCount,
    @Schema(description = "total room participants (incl. observers)", example = "200") Integer maxParticipants,
    @Schema(description = "FOR + AGAINST debaters", example = "20") Integer maxDebaters,
    @Schema(description = "Minimal club snapshot (id, title, banner) for club-scoped debates") ClubInfo club
) {
    @Builder
    public record CreatorInfo(
        @Schema(description = "User ID of the debate creator", example = "1") Integer userId,
        @Schema(description = "First name of the creator", example = "John") String firstName,
        @Schema(description = "Last name of the creator", example = "Doe") String lastName,
        @Schema(description = "Username of the creator", example = "john_doe42") String userName,
        @Schema(description = "Profile picture URL", example = "https://media.contraz.app/3/abc.jpg") String profilePictureId
    ) {}
}
