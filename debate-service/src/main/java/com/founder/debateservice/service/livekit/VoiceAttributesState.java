package com.founder.debateservice.service.livekit;

import lombok.Builder;

@Builder
public record VoiceAttributesState(
        String role,
        String side,
        String mic,
        Integer micBy,
        Long micAt,
        Integer hand,
        Long handAt,
        Integer budget,
        Integer budgetLeft,
        String track
) {}
