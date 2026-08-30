package com.founder.debateapp.kafka.inbound.club;

public record ClubCreatedEvent(
        Integer clubId,
        String title,
        String description,
        String rules,
        String bannerRef,
        String visibility,
        Integer creatorUserId,
        boolean deleted
) {}
