package com.founder.debateapp.event.vote;

import java.time.Instant;

public record VoteOpenedEvent(
        Integer debateId,
        String voteStatus,
        Instant voteEndsAt
) {}
