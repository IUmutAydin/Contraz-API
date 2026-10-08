package com.founder.debateservice.event.debate;

import lombok.Builder;

@Builder
public record DebateDeletedEvent(
        Integer debateId
) {}
