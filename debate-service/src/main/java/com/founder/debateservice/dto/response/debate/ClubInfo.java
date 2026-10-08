package com.founder.debateservice.dto.response.debate;

import lombok.Builder;

@Builder
public record ClubInfo(
        Integer clubId,
        String title,
        String description,
        String rules,
        String bannerRef,
        String visibility,
        boolean deleted
) {}
