package com.founder.debateapp.dto.response.debate;

import java.util.List;

public record ChatPageResponse(
    List<ChatMessageResponse> messages,
    boolean hasOlder,
    boolean hasNewer
) {}
