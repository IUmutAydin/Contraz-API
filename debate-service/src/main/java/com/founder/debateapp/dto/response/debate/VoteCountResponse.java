package com.founder.debateapp.dto.response.debate;

import lombok.Builder;

@Builder
public record VoteCountResponse(
    long forVotes,
    long againstVotes,
    long totalVotes,
    String voteStatus
) {
    public VoteCountResponse(long forVotes, long againstVotes, long totalVotes) {
        this(forVotes, againstVotes, totalVotes, null);
    }

    public VoteCountResponse(long forVotes, long againstVotes, long totalVotes, String voteStatus) {
        this.forVotes = forVotes;
        this.againstVotes = againstVotes;
        this.totalVotes = totalVotes;
        this.voteStatus = voteStatus;
    }
}
