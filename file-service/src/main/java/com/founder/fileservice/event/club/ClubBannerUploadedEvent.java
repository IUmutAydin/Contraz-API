package com.founder.fileservice.event.club;

public record ClubBannerUploadedEvent(
        Integer clubId,
        String bannerUrl
) {}
