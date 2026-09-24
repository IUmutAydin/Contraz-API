package com.founder.debateapp.event.debate;

import lombok.Builder;

@Builder
public record DebateDeletedEvent(
        Integer debateId
) {}
