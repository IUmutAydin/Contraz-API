package com.founder.userservice.dto.response.club;

import com.founder.userservice.entity.club.ClubVisibility;
import lombok.Builder;

@Builder
public record ClubResponse(
        Integer id,
        String title,
        String description,
        String rules,
        String bannerRef,
        ClubVisibility visibility,
        Integer creatorUserId,
        long memberCount
) {}
