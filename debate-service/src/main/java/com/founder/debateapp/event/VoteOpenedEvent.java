package com.founder.debateapp.event;

import java.time.Instant;

public record VoteOpenedEvent(
        Integer debateId,
        String voteStatus,
        Instant voteEndsAt
) {}
