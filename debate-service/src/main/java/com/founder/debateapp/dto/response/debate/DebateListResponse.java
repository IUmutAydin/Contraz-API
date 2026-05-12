package com.founder.debateapp.dto.response.debate;

import lombok.Builder;
import lombok.With;

import java.time.Instant;
import java.util.List;

@Builder
@With
public record DebateListResponse(
    Integer debateId,
    String title,
    String description,
    String status,
    String format,
    String visibility,
    List<String> tags,
    CreatorInfo creator,
    Instant scheduledAt,
    Instant startedAt,
    Integer durationMinutes,
    Instant createdAt,
    Integer participantCount
) {
    @Builder
    public record CreatorInfo(
        Integer userId,
        String firstName,
        String lastName,
        String userName,
        String profilePictureId
    ) {}
}
