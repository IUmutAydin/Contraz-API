package com.founder.debateapp.dto.response.debate;

import java.util.List;

public record ArgumentPageResponse(
    List<ArgumentResponse> arguments,
    boolean hasOlder,
    boolean hasNewer
) {}
