package com.founder.debateapp.dto.response.debate;

public record VoteCountResponse(
    long forVotes,
    long againstVotes,
    long totalVotes
) {}
