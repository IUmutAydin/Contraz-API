package com.founder.fileservice.event.club;

public record ClubBannerUploadedEvent(
        Integer clubId,
        Integer fileId,
        String bannerUrl,
        String objectKey
) {}
