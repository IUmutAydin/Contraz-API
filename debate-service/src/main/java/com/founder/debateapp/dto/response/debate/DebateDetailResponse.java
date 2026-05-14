package com.founder.debateapp.dto.response.debate;

import lombok.Builder;
import lombok.With;

import java.time.Instant;
import java.util.List;

@Builder
@With
public record DebateDetailResponse(
    Integer id,
    String title,
    String description,
    String status,
    String format,
    String visibility,
    String language,
    Integer maxParticipants,
    Instant scheduledAt,
    Instant startedAt,
    Instant endedAt,
    Integer durationMinutes,
    String rules,
    List<String> tags,
    CreatorInfo creator,
    Instant createdAt,
    Instant updatedAt,
    Integer participantCount,
    Outcome outcome
) {
    @Builder
    public record CreatorInfo(
        Integer userId,
        String firstName,
        String lastName,
        String userName,
        String profilePictureId
    ) {}

    @Builder
    public record Outcome(
        String winningSide,
        String resultType,
        Integer totalVotesCast,
        Integer forVotes,
        Integer againstVotes,
        Instant decidedAt
    ) {}
}
