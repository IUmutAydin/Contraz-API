package com.founder.userservice.kafka.inbound.club;

public record ClubBannerUploadedEvent(
        Integer clubId,
        String bannerUrl
) {}
