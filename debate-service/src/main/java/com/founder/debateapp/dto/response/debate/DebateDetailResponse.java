package com.founder.debateapp.dto.response.debate;

import lombok.Builder;
import lombok.With;

import java.time.Instant;
import java.util.List;

@Builder
@With
public record DebateDetailResponse(
    Integer debateId,
    String title,
    String slug,
    String topic,
    String description,
    String status,
    String format,
    String visibility,
    String language,
    Integer maxParticipants,
    Integer minUpvotesToWin,
    Instant scheduledAt,
    Instant startedAt,
    Instant endedAt,
    Integer durationMinutes,
    String coverImageUrl,
    String rules,
    List<String> tags,
    Integer creatorId,
    String creatorFirstName,
    String creatorLastName,
    String creatorUserName,
    Instant createdAt,
    Instant updatedAt,
    Integer participantCount,
    Outcome outcome
) {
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
