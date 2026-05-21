package com.founder.debateapp.dto.response.debate;

import lombok.Builder;

@Builder
public record VoteCountResponse(
    long forVotes,
    long againstVotes,
    long totalVotes,
    String voteStatus
) {}
