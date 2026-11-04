package com.founder.debateservice.dto.response.debate;

import com.founder.debateservice.entity.debate.MvpVoteResult;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.With;

import java.time.Instant;
import java.util.List;

@Builder
@With
public record DebateDetailResponse(
    @Schema(description = "Unique debate identifier", example = "1") Integer id,
    @Schema(description = "Title of the debate", example = "Should AI Replace Human Teachers?") String title,
    @Schema(description = "Detailed description of the debate topic", example = "Exploring the pros and cons of AI-driven education") String description,
    @Schema(description = "Current status of the debate", example = "LIVE") String status,
    @Schema(description = "Debate format", example = "ONE_VS_ONE") String format,
    @Schema(description = "Visibility level", example = "PUBLIC") String visibility,
    @Schema(description = "ISO 639-1 language code", example = "en") String language,
    @Schema(description = "Maximum total room participants (creator, moderators, debaters and observers); cannot be changed after creation", example = "200") Integer maxParticipants,
    @Schema(description = "Maximum number of debaters (FOR + AGAINST); fixed to 2 for ONE_VS_ONE; cannot be changed after creation", example = "20") Integer maxDebaters,
    @Schema(description = "Scheduled start time", example = "2026-07-01T18:00:00Z") Instant scheduledAt,
    @Schema(description = "Actual start time", example = "2026-07-01T18:00:12Z") Instant startedAt,
    @Schema(description = "Actual end time", example = "2026-07-01T19:00:05Z") Instant endedAt,
    @Schema(description = "Debate duration in minutes", example = "60") Integer durationMinutes,
    @Schema(description = "Custom rules for the debate", example = "No personal attacks; cite sources for claims") String rules,
    @Schema(description = "Tags for categorizing the debate", example = "[\"education\",\"technology\"]") List<String> tags,
    @Schema(description = "Creator information") CreatorInfo creator,
    @Schema(description = "Timestamp when the debate was created", example = "2026-06-15T10:30:00Z") Instant createdAt,
    @Schema(description = "Timestamp when the debate was last updated", example = "2026-06-15T12:00:00Z") Instant updatedAt,
    @Schema(description = "Number of participants currently in the debate", example = "7") Integer participantCount,
    @Schema(description = "Number of FOR and AGAINST accepted participants, excluding observers", example = "5") Integer sideCount,
    @Schema(description = "Debate outcome, populated after the debate ends") Outcome outcome,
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

    @Builder
    @With
    public record Outcome(
        @Schema(description = "The side that won the debate", example = "FOR") String winningSide,
        @Schema(description = "How the result was determined", example = "MAJORITY_VOTE") String resultType,
        @Schema(description = "Total number of votes cast", example = "24") Integer totalVotesCast,
        @Schema(description = "Number of votes for the FOR side", example = "14") Integer forVotes,
        @Schema(description = "Number of votes for the AGAINST side", example = "10") Integer againstVotes,
        @Schema(description = "Timestamp when the outcome was decided", example = "2026-07-01T19:00:05Z") Instant decidedAt,
        @Schema(description = "MVP vote results ordered by vote count descending") List<MvpVoteResult> mvpVotes
    ) {}
}
