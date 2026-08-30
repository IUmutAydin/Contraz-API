package com.founder.userservice.kafka.inbound.club;

public record ClubBannerUploadedEvent(
        Integer clubId,
        Integer fileId,
        String bannerUrl,
        String objectKey
) {}
